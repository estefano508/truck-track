
import { useNavigate } from "react-router-dom";
import RegistroFormulario from "../components/auth/RegistroFormulario";
import { registrarUsuario as crearUsuario } from "../services/authService";

function Registro() {
    const navigate = useNavigate();

    async function registrarUsuario(datos) {
        try {
            await crearUsuario(datos);
            alert("Cuenta creada. Ya puedes iniciar sesión.");
            navigate("/login");
        } catch (error) {
            alert(error.message);
        }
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