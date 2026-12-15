import { useId } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import "./validacion.css";

export function useFormulario(esquema, valores = {}) {
    const prefijo = useId();
    const form = useForm({ mode: "all", resolver: zodResolver(esquema), defaultValues: valores });
    const { isSubmitting, isValid, errors } = form.formState;
    const id = nombre => prefijo + "-" + nombre;

    // Los errores locales y los que devuelve Spring se anuncian en el mismo lugar.
    function campo(nombre, opciones) {
        return { ...form.register(nombre, opciones), "aria-invalid": Boolean(errors[nombre]),
            "aria-describedby": errors[nombre] ? id(nombre) : undefined };
    }
    function aviso(nombre) {
        return errors[nombre] && <small role="alert" className="error-validacion" id={id(nombre)}>
            {errors[nombre].message}
        </small>;
    }
    function fallo(error) {
        const entradas = Object.entries(error.campos || {});
        if (!entradas.length) form.setError("root", { message: error.message });
        entradas.forEach(([nombre, message], indice) =>
            form.setError(nombre, { type: "server", message }, { shouldFocus: !indice }));
    }
    function enviar(accion) {
        return form.handleSubmit(async (valores, evento) => {
            try { await accion(valores, evento); }
            catch (error) { fallo(error); }
        });
    }
    return { ...form, campo, aviso, fallo, enviar,
        bloqueado: !isValid || isSubmitting || Object.keys(errors).some(k => k !== "root") };
}
