import { useFormulario } from "../../validacion/useFormulario";
import { login } from "../../validacion/esquemas";
import MarcaFlota from "../MarcaFlota";

function LoginFormulario({ onIniciarSesion, onIrRegistro }) {

    const form = useFormulario(login);
    async function guardar(datos) {
        await onIniciarSesion(datos);
    }

    return (
        <section className="auth-card">

            <MarcaFlota />
            <h1>Iniciar sesión</h1>
            <p>Ingresa tus credenciales para administrar tu flota.</p>

            <form noValidate onSubmit={form.enviar(guardar)}>

                <label htmlFor="usuarioLogin">
                    Nombre de usuario
                </label>

                <input
                    id="usuarioLogin"
                    type="text"
                    {...form.campo("username")}
                    placeholder="Ingresa tu usuario"
                    required
                />
                {form.aviso("username")}

                <label htmlFor="claveLogin">
                    Contraseña
                </label>

                <input
                    id="claveLogin"
                    type="password"
                    {...form.campo("password")}
                    placeholder="Ingresa tu contraseña"
                    required
                />
                {form.aviso("password")}

                {form.aviso("root")}
                <button type="submit" disabled={form.bloqueado}>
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
