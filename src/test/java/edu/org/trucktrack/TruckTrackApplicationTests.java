package edu.org.trucktrack;

import edu.org.trucktrack.accidente.service.GeoJsonImportador;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = {"spring.sql.init.mode=never", "TRUCKTRACK_JWT_SECRET=solo-para-el-contexto-aislado-de-prueba"})
class TruckTrackApplicationTests {

    // El arranque de prueba comprueba el cableado sin ejecutar la carga de datos real.
    @MockitoBean
    GeoJsonImportador importador;

    @Test
    void contextLoads() {
    }

}
