import { useEffect, useState } from "react";
import { obtenerUsuarioActual } from "./services/authService";

import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";

import Login from "./pages/Login";
import Registro from "./pages/Registro";
import Conductores from "./pages/Conductores";
import Operaciones from "./pages/Operaciones";
import IntegracionConductores from "./pages/IntegracionConductores";

import "./styles/estilos.css";

// Esperar la respuesta del servidor evita mostrar datos de administración sin permiso.
function SoloAdmin({ children }) {
  const [perfil, setPerfil] = useState(null);
  useEffect(() => {
    let activo = true;
    obtenerUsuarioActual().then(usuario => {
      if (activo) setPerfil(usuario);
    }).catch(() => { if (activo) setPerfil(false); });
    return () => { activo = false; };
  }, []);
  if (perfil === null) return <p>Verificando permisos…</p>;
  if (!perfil) return <Navigate to="/login" replace />;
  return perfil.rol === "ADMIN" ? children : <Navigate to="/operaciones" replace />;
}

function App() {

  return (
      <BrowserRouter>
        <Routes>

          <Route path="/" element={<Navigate to="/login" replace />} />

          <Route path="/login" element={<Login />} />

          <Route path="/registro" element={<Registro />} />

          <Route path="/conductores" element={<SoloAdmin><Conductores /></SoloAdmin>} />
          <Route path="/conductores/soap" element={<SoloAdmin><IntegracionConductores /></SoloAdmin>} />

          <Route path="/operaciones" element={<Operaciones />} />

          <Route path="/dashboard" element={<Operaciones />} />

        </Routes>
      </BrowserRouter>
  );
}

export default App;
