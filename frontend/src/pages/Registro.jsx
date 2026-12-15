
import { useNavigate } from "react-router-dom";
import RegistroFormulario from "../components/Auth/RegistroFormulario";
import { registrarUsuario as crearUsuario } from "../services/authService";

function Registro() {
    const navigate = useNavigate();

    async function registrarUsuario(datos) {
        await crearUsuario(datos);
        alert("Cuenta creada. Ya puedes iniciar sesión.");
        navigate("/login");
    }

    return (
        <main className="auth-contenedor">
            <RegistroFormulario
                onRegistrar={registrarUsuario}
                onIrLogin={() => navigate("/login")}
            />
        </main>
    );
}

export default Registro;