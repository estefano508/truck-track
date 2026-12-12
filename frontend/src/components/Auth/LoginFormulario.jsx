
import { useState } from "react";
import MarcaFlota from "../MarcaFlota";

function LoginFormulario({ onIniciarSesion, onIrRegistro }) {

    const [usuario, setUsuario] = useState("");
    const [clave, setClave] = useState("");

    async function manejarLogin(evento) {
        evento.preventDefault();

        const datos = {
            username: usuario.trim(),
            password: clave
        };

        await onIniciarSesion(datos);
    }

    return (
        <section className="auth-card">

            <MarcaFlota />
            <h1>Iniciar sesión</h1>
            <p>Ingresa tus credenciales para administrar tu flota.</p>

            <form onSubmit={manejarLogin}>

                <label htmlFor="usuarioLogin">
                    Nombre de usuario
                </label>

                <input
                    id="usuarioLogin"
                    type="text"
                    value={usuario}
                    onChange={(e) => setUsuario(e.target.value)}
                    placeholder="Ingresa tu usuario"
                    required
                />

                <label htmlFor="claveLogin">
                    Contraseña
                </label>

                <input
                    id="claveLogin"
                    type="password"
                    value={clave}
                    onChange={(e) => setClave(e.target.value)}
                    placeholder="Ingresa tu contraseña"
                    required
                />

                <button type="submit">
                    Iniciar sesión
                </button>

            </form>

            <p>
                ¿Todavía no tienes una cuenta?
                {" "}
                <button
                    type="button"
                    className="auth-link"
                    onClick={onIrRegistro}
                >
                    Regístrate
                </button>
            </p>

        </section>
    );
}

export default LoginFormulario;
