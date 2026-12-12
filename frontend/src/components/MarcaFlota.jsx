function MarcaFlota({ compacta = false }) {
    return (
        <div className={`marca-flota${compacta ? " marca-flota-compacta" : ""}`}>
            <span className="marca-flota-icono" aria-hidden="true">
                <svg viewBox="0 0 48 48" fill="none">
                    <path d="M10 27.5 13.2 18a4 4 0 0 1 3.8-2.7h14a4 4 0 0 1 3.8 2.7l3.2 9.5" />
                    <path d="M8 27.5h32v9a2 2 0 0 1-2 2h-3v-4H13v4h-3a2 2 0 0 1-2-2v-9Z" />
                    <path d="M14 27.5h20l-2.3-7.2a2 2 0 0 0-1.9-1.3H18.2a2 2 0 0 0-1.9 1.3L14 27.5Z" />
                    <path d="M18 10h12M24 7v3" />
                    <circle cx="15.5" cy="31.5" r="1.5" />
                    <circle cx="32.5" cy="31.5" r="1.5" />
                </svg>
            </span>
            <span className="marca-flota-texto">
                <strong>Ruta<span>+</span></strong>
                {!compacta && <small>GESTIÓN DE FLOTA</small>}
            </span>
        </div>
    );
}

export default MarcaFlota;
