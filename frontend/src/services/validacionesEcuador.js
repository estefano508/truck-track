const provincias = {
    A: "Azuay",
    B: "Bolívar",
    U: "Cañar",
    C: "Carchi",
    D: "Zamora Chinchipe",
    H: "Chimborazo",
    X: "Cotopaxi",
    O: "El Oro",
    E: "Esmeraldas",
    W: "Galápagos",
    G: "Guayas",
    I: "Imbabura",
    L: "Loja",
    R: "Los Ríos",
    M: "Manabí",
    V: "Morona Santiago",
    N: "Napo",
    Q: "Orellana",
    S: "Pastaza",
    P: "Pichincha",
    Y: "Santa Elena",
    Z: "Santo Domingo de los Tsáchilas",
    K: "Sucumbíos",
    T: "Tungurahua"
};

export function obtenerProvinciaPlaca(placa) {
    return provincias[placa?.trim().charAt(0).toUpperCase()] || "";
}

export function esPlacaEcuatoriana(placa) {
    return /^[A-Z]{3}-\d{3,4}$/.test(placa || "")
        && Boolean(obtenerProvinciaPlaca(placa));
}

export function esCedulaEcuatoriana(cedula) {
    if (!/^\d{10}$/.test(cedula || "")) return false;

    const region = Number(cedula.slice(0, 2));
    if (region < 1 || region > 24 || Number(cedula[2]) > 5) return false;

    const digitos = [...cedula].map(Number);
    const suma = digitos.slice(0, 9).reduce((total, digito, indice) => {
        if (indice % 2 === 1) return total + digito;
        const duplicado = digito * 2;
        return total + (duplicado > 9 ? duplicado - 9 : duplicado);
    }, 0);

    return (10 - (suma % 10)) % 10 === digitos[9];
}
