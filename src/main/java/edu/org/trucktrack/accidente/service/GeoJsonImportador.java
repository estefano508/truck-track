package edu.org.trucktrack.accidente.service;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class GeoJsonImportador implements ApplicationRunner {
    private static final String GEOJSON_RESOURCE =
            "classpath:Data/siniestros_ant_2026.geojson";
    private static final String INSERT_SQL = """
            INSERT INTO accidentes_viales
                (codigo_externo, ubicacion, mes, dia_semana, franja_horaria,
                 codigo_canton, codigo_parroquia, zona, tipo_siniestro, causa_probable,
                 fallecidos, lesionados, vehiculos, coordenada_corregida, propiedades_originales)
            VALUES (?, ST_SetSRID(ST_MakePoint(?, ?), 4326), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?,
                    ?::jsonb, ?, ?::jsonb)
            ON CONFLICT (codigo_externo) DO NOTHING
            """;

    private final ResourceLoader resourceLoader;
    private final JsonMapper jsonMapper;
    private final JdbcTemplate jdbc;

    public GeoJsonImportador(ResourceLoader resourceLoader, JsonMapper jsonMapper, JdbcTemplate jdbc) {
        this.resourceLoader = resourceLoader;
        this.jsonMapper = jsonMapper;
        this.jdbc = jdbc;
    }

    // Inicializa el catálogo geográfico a partir del recurso incluido.
    @Override
    public void run(ApplicationArguments args) {
        Resource resource = resourceLoader.getResource(GEOJSON_RESOURCE);
        if (!resource.exists()) throw new IllegalStateException("No se encontró " + GEOJSON_RESOURCE);
        final JsonNode geoJson;
        try (var input = resource.getInputStream()) {
            geoJson = jsonMapper.readTree(input);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el GeoJSON de accidentes", e);
        }
        JsonNode features = geoJson.get("features");
        if (features == null || !features.isArray()) {
            throw new IllegalStateException("El GeoJSON no contiene una colección de features válida");
        }

        List<Object[]> rows = new ArrayList<>(features.size());
        for (JsonNode feature : features) rows.add(mapFeature(feature));
        int insertados = 0;
        for (int inicio = 0; inicio < rows.size(); inicio += 500) {
            List<Object[]> lote = rows.subList(inicio, Math.min(inicio + 500, rows.size()));
            int[] resultados = jdbc.batchUpdate(INSERT_SQL, lote);
            for (int resultado : resultados) if (resultado > 0) insertados += resultado;
        }
        if (insertados > 0) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
                    "Importados {0} accidentes GeoJSON nuevos; total en la tabla: {1}",
                    insertados, jdbc.queryForObject("SELECT COUNT(*) FROM accidentes_viales", Integer.class));
        }
    }

    private Object[] mapFeature(JsonNode feature) {
        JsonNode id = feature.get("id");
        JsonNode geometry = feature.get("geometry");
        JsonNode coordinates = geometry == null ? null : geometry.get("coordinates");
        JsonNode properties = feature.get("properties");
        if (id == null || id.isNull() || geometry == null
                || !"Point".equals(geometry.path("type").asString())
                || coordinates == null || !coordinates.isArray() || coordinates.size() != 2
                || properties == null || !properties.isObject()) {
            throw new IllegalStateException("Feature GeoJSON inválido: falta id, Point, coordenadas o propiedades");
        }
        double longitud = coordinates.get(0).asDouble(Double.NaN);
        double latitud = coordinates.get(1).asDouble(Double.NaN);
        if (!Double.isFinite(longitud) || !Double.isFinite(latitud)
                || longitud < -180 || longitud > 180 || latitud < -90 || latitud > 90) {
            throw new IllegalStateException("Feature GeoJSON con coordenadas fuera de rango: " + id.asString());
        }
        String vehiculos = properties.has("v") ? properties.get("v").toString() : "null";
        String propiedadesOriginales = feature.toString();
        return new Object[]{
                id.asString(), longitud, latitud,
                integer(properties, "m"), integer(properties, "w"), integer(properties, "h"),
                text(properties, "c"), text(properties, "p"), integer(properties, "z"),
                integer(properties, "t"), text(properties, "a"),
                integerOrZero(properties, "f"), integerOrZero(properties, "l"),
                vehiculos, properties.has("q"), propiedadesOriginales
        };
    }

    private Integer integer(JsonNode object, String field) {
        JsonNode value = object.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isIntegralNumber() || !value.canConvertToInt()) {
            throw new IllegalStateException("Propiedad GeoJSON inválida: " + field);
        }
        return value.asInt();
    }

    private int integerOrZero(JsonNode object, String field) {
        Integer value = integer(object, field);
        return value == null ? 0 : value;
    }

    private String text(JsonNode object, String field) {
        JsonNode value = object.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.isTextual()) throw new IllegalStateException("Propiedad GeoJSON inválida: " + field);
        return value.asString();
    }
}
