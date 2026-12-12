
import { useNavigate } from "react-router-dom";
import LoginFormulario from "../components/auth/LoginFormulario";
import { iniciarSesion as autenticar } from "../services/authService";

function Login() {
    const navigate = useNavigate();

    async function iniciarSesion(datos) {
        try {
            await autenticar(datos);
            navigate("/operaciones");
        } catch (error) {
            alert(error.message);
        }
    }

    return (
        <main className="auth-contenedor">
            <LoginFormulario
                onIniciarSesion={iniciarSesion}
                onIrRegistro={() => navigate("/registro")}
            />
        </main>
    );
}

export default Login;
