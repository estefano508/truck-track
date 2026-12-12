
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";

import Login from "./pages/Login";
import Registro from "./pages/Registro";
import Conductores from "./pages/Conductores";
import Operaciones from "./pages/Operaciones";
import IntegracionConductores from "./pages/IntegracionConductores";

import "./styles/estilos.css";

function App() {

  return (
      <BrowserRouter>
        <Routes>

          <Route path="/" element={<Navigate to="/login" replace />} />

          <Route path="/login" element={<Login />} />

          <Route path="/registro" element={<Registro />} />

          <Route path="/conductores" element={<Conductores />} />
          <Route path="/conductores/soap" element={<IntegracionConductores />} />

          <Route path="/operaciones" element={<Operaciones />} />

          <Route path="/dashboard" element={<Operaciones />} />

        </Routes>
      </BrowserRouter>
  );
}

export default App;
