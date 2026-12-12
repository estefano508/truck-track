import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { cerrarSesion } from "../services/authService";

function BotonCerrarSesion() {
    const [cerrandoSesion, setCerrandoSesion] = useState(false);
    const navigate = useNavigate();

    async function manejarCierreSesion() {
        setCerrandoSesion(true);

        try {
            await cerrarSesion();
            navigate("/login", { replace: true });
        } catch (error) {
            window.alert(`No se pudo cerrar la sesión: ${error.message}`);
        } finally {
            setCerrandoSesion(false);
        }
    }

    return (
        <button
            className="boton-cerrar-sesion"
            type="button"
            onClick={manejarCierreSesion}
            disabled={cerrandoSesion}
        >
            {cerrandoSesion ? "Cerrando..." : "Cerrar sesión"}
        </button>
    );
}

export default BotonCerrarSesion;
