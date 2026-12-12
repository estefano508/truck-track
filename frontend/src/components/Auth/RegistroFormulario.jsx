
import { useState } from "react";
import MarcaFlota from "../MarcaFlota";
import { esCedulaEcuatoriana } from "../../services/validacionesEcuador";

function RegistroFormulario({ onRegistrar, onIrLogin }) {

    const [nombre, setNombre] = useState("");
    const [correo, setCorreo] = useState("");
    const [cedula, setCedula] = useState("");
    const [cedulaError, setCedulaError] = useState("");
    const [usuario, setUsuario] = useState("");
    const [clave, setClave] = useState("");
    const [confirmarClave, setConfirmarClave] = useState("");

    async function manejarRegistro(evento) {
        evento.preventDefault();

        if (!esCedulaEcuatoriana(cedula)) {
            setCedulaError("Ingresa una cédula ecuatoriana válida de 10 dígitos.");
            return;
        }

        if (clave !== confirmarClave) {
            alert("Las contraseñas no coinciden.");
            return;
        }

        const datos = {
            nombreCompleto: nombre.trim(),
            correo: correo.trim(),
            username: usuario.trim(),
            password: clave,
            cedula: cedula.trim()
        };

        await onRegistrar(datos);
    }

    return (
        <section className="auth-card">

            <MarcaFlota />
            <h1>Crear una cuenta</h1>
            <p>Crea tu cuenta de conductor para planificar rutas y registrar tus entregas.</p>

            <form onSubmit={manejarRegistro}>

                <label htmlFor="nombre">Nombre completo</label>
                <input
                    id="nombre"
                    type="text"
                    value={nombre}
                    onChange={(e) => setNombre(e.target.value)}
                    placeholder="Ingresa tu nombre"
                    required
                />

                <label htmlFor="correo">Correo electrónico</label>
                <input
                    id="correo"
                    type="email"
                    value={correo}
                    onChange={(e) => setCorreo(e.target.value)}
                    placeholder="ejemplo@correo.com"
                    required
                />

                <label htmlFor="cedula">Cédula ecuatoriana</label>
                <input
                    id="cedula"
                    type="text"
                    inputMode="numeric"
                    autoComplete="off"
                    value={cedula}
                    onChange={(e) => {
                        const valor = e.target.value.replace(/\D/g, "").slice(0, 10);
                        setCedula(valor);
                        setCedulaError(valor.length === 10 && !esCedulaEcuatoriana(valor)
                            ? "La cédula ingresada no supera la validación ecuatoriana."
                            : "");
                    }}
                    placeholder="Ej. 0931811087"
                    pattern="[0-9]{10}"
                    title="Ingresa los 10 dígitos de tu cédula ecuatoriana"
                    aria-invalid={Boolean(cedulaError)}
                    aria-describedby={cedulaError ? "cedula-error" : undefined}
                    required
                />
                {cedulaError && <small id="cedula-error" className="campo-error" role="alert">{cedulaError}</small>}

                <label htmlFor="usuario">Nombre de usuario</label>
                <input
                    id="usuario"
                    type="text"
                    value={usuario}
                    onChange={(e) => setUsuario(e.target.value)}
                    placeholder="Crea tu usuario"
                    required
                />

                <label htmlFor="clave">Contraseña</label>
                <input
                    id="clave"
                    type="password"
                    value={clave}
                    onChange={(e) => setClave(e.target.value)}
                    placeholder="Crea una contraseña"
                    minLength="8"
                    required
                />

                <label htmlFor="confirmarClave">
                    Confirmar contraseña
                </label>
                <input
                    id="confirmarClave"
                    type="password"
                    value={confirmarClave}
                    onChange={(e) => setConfirmarClave(e.target.value)}
                    placeholder="Repite tu contraseña"
                    minLength="8"
                    required
                />

                <button type="submit">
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