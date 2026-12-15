import { useFormulario } from "../../validacion/useFormulario";
import { registro } from "../../validacion/esquemas";
import MarcaFlota from "../MarcaFlota";

function RegistroFormulario({ onRegistrar, onIrLogin }) {

    const form = useFormulario(registro);
    async function guardar(datos) {
        const { nombreCompleto, username, password, cedula, correo } = datos;
        await onRegistrar({ nombreCompleto, username, password, cedula, correo });
    }

    return (
        <section className="auth-card">

            <MarcaFlota />
            <h1>Crear una cuenta</h1>
            <p>Crea tu cuenta de conductor para planificar rutas y registrar tus entregas.</p>

            <form noValidate onSubmit={form.enviar(guardar)}>

                <label htmlFor="nombre">Nombre completo</label>
                <input
                    id="nombre"
                    type="text"
                    {...form.campo("nombreCompleto")}
                    placeholder="Ingresa tu nombre"
                    required
                />
                {form.aviso("nombreCompleto")}

                <label htmlFor="correo">Correo electrónico</label>
                <input
                    id="correo"
                    type="email"
                    {...form.campo("correo")}
                    placeholder="ejemplo@correo.com"
                    required
                />
                {form.aviso("correo")}

                <label htmlFor="cedula">Cédula ecuatoriana</label>
                <input
                    id="cedula"
                    type="text"
                    inputMode="numeric"
                    autoComplete="off"
                    {...form.campo("cedula")}
                    placeholder="Ej. 0931811087"
                    pattern="[0-9]{10}"
                    title="Ingresa los 10 dígitos de tu cédula ecuatoriana"
                    required
                />
                {form.aviso("cedula")}

                <label htmlFor="usuario">Nombre de usuario</label>
                <input
                    id="usuario"
                    type="text"
                    {...form.campo("username")}
                    placeholder="Crea tu usuario"
                    required
                />
                {form.aviso("username")}

                <label htmlFor="clave">Contraseña</label>
                <input
                    id="clave"
                    type="password"
                    {...form.campo("password", { deps: "confirmarClave" })}
                    placeholder="Crea una contraseña"
                    minLength="8"
                    required
                />
                {form.aviso("password")}

                <label htmlFor="confirmarClave">
                    Confirmar contraseña
                </label>
                <input
                    id="confirmarClave"
                    type="password"
                    {...form.campo("confirmarClave")}
                    placeholder="Repite tu contraseña"
                    minLength="8"
                    required
                />
                {form.aviso("confirmarClave")}

                {form.aviso("root")}
                <button type="submit" disabled={form.bloqueado}>
                    Registrarme
                </button>

            </form>

            <p>
                ¿Ya tienes una cuenta?
                {" "}
                <button
                    type="button"
                    className="auth-link"
                    onClick={onIrLogin}
                >
                    Inicia sesión
                </button>
            </p>

        </section>
    );
}

export default RegistroFormulario;