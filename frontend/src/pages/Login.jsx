
import { useNavigate } from "react-router-dom";
import LoginFormulario from "../components/Auth/LoginFormulario";
import { iniciarSesion as autenticar } from "../services/authService";

function Login() {
    const navigate = useNavigate();

    async function iniciarSesion(datos) {
        await autenticar(datos);
        navigate("/operaciones");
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
