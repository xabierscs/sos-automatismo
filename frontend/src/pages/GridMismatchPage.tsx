import { useEffect, useRef, useState } from "react";
import {
  createGridSession,
  getGridCount,
  getGridSession,
  startGridOperation,
  type GridMarket,
  type GridOperation,
  type GridTaskSession,
  type GridCounts,
  type GridCountKey,
} from "../api/grids";
import { ConfirmDialog } from "../components/ConfirmDialog";

const MARKETS: Array<{
  code: GridMarket;
  name: string;
  storeId: number;
}> = [
  { code: "GB", name: "ZARA UK", storeId: 10706 },
  { code: "EK", name: "ZARA EK", storeId: 10701 },
  { code: "US", name: "ZARA US", storeId: 11719 },
];

export function GridMismatchPage() {
  const [session, setSession] = useState<GridTaskSession | null>(null);
  const [markets, setMarkets] = useState<GridMarket[]>([]);
  const [pendingOperation, setPendingOperation] =
    useState<GridOperation | null>(null);
  const [error, setError] = useState("");
  const [counts, setCounts] = useState<Partial<GridCounts>>({});
  const [countsError, setCountsError] = useState("");
  const [refreshingCounts, setRefreshingCounts] = useState(false);
  const logRef = useRef<HTMLDivElement>(null);
  const running = session?.status === "RUNNING";

  useEffect(() => {
    void createGridSession()
      .then(setSession)
      .catch((reason) =>
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo crear la sesión",
        ),
      );
  }, []);

  useEffect(() => {
    if (session?.status === "RUNNING") return;
    void refreshCounts();
  }, [session?.status]);

  async function refreshCounts() {
    setRefreshingCounts(true);
    setCounts({});
    setCountsError("");
    const keys: GridCountKey[] = [
      "activeNotIndexed",
      "inactiveIndexed",
      "groupsWithoutActiveProducts",
    ];
    const results = await Promise.allSettled(
      keys.map(async (key) => {
        const value = await getGridCount(key);
        setCounts((current) => ({ ...current, [key]: value }));
      }),
    );
    if (results.some((result) => result.status === "rejected")) {
      setCountsError("No se pudieron cargar todos los conteos");
    }
    setRefreshingCounts(false);
  }

  useEffect(() => {
    if (!session || !running) return;
    const timer = window.setInterval(() => {
      void getGridSession(session.id)
        .then(setSession)
        .catch((reason) =>
          setError(
            reason instanceof Error
              ? reason.message
              : "No se pudo consultar la sesión",
          ),
        );
    }, 1000);
    return () => window.clearInterval(timer);
  }, [running, session?.id]);

  useEffect(() => {
    if (logRef.current) logRef.current.scrollTop = logRef.current.scrollHeight;
  }, [session?.logs.length]);

  function toggleMarket(market: GridMarket) {
    setMarkets((current) =>
      current.includes(market)
        ? current.filter((value) => value !== market)
        : [...current, market],
    );
  }

  async function run(operation: GridOperation) {
    if (!session) return;
    setPendingOperation(null);
    setError("");
    try {
      setSession(
        await startGridOperation(
          session.id,
          operation,
          operation === "CLEAN" ? markets : [],
        ),
      );
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo iniciar la operación",
      );
    }
  }

  return (
    <main>
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>TAREAS OPERATIVAS / GRIDS</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>

      <header className="task-hero grids-hero">
        <div>
          <span className="eyebrow">Index maintenance</span>
          <h1>
            Descuadre
            <br />
            Grids.
          </h1>
        </div>
        <p>
          Corrige flags y grupos inconsistentes en Aurora o limpia los índices
          de producto y grupo para los mercados seleccionados.
        </p>
      </header>

      <section className="grids-workspace" aria-label="Operaciones de grids">
        <div className="grids-controls">
          <div className="grid-counts" aria-label="Conteos de grids">
            <CountCard
              code="C-01"
              title="Activos no indexados"
              value={counts?.activeNotIndexed}
            />
            <CountCard
              code="C-02"
              title="No activos indexados"
              value={counts?.inactiveIndexed}
            />
            <CountCard
              code="C-03"
              title="Grupos sin activos"
              value={counts?.groupsWithoutActiveProducts}
            />
          </div>
          <div className="counts-toolbar">
            <span>ESTADO ACTUAL DE AURORA</span>
            <button
              className="secondary"
              disabled={running || refreshingCounts}
              onClick={() => void refreshCounts()}
            >
              {refreshingCounts ? "ACTUALIZANDO…" : "REFRESCAR CONTEOS"}
            </button>
          </div>
          {countsError && <p className="counts-error">{countsError}</p>}
          <div className="section-heading grids-section-heading">
            <span>01</span>
            <h2>CUADRE DE DATOS</h2>
            <span>AURORA + IMPORTER</span>
          </div>
          <article className="grid-operation-card">
            <span className="operation-code">OPS-GRID-01</span>
            <h3>Ejecutar cuadre</h3>
            <p>
              Activa productos ACTIVE, desactiva productos no activos y elimina
              de las parrillas los grupos sin productos activos.
            </p>
            <button
              disabled={!session || running}
              onClick={() => setPendingOperation("CUADRE")}
            >
              EJECUTAR CUADRE
            </button>
          </article>

          <div className="section-heading grids-section-heading">
            <span>02</span>
            <h2>CLEAN DE MERCADOS</h2>
            <span>PRODUCT + GROUP</span>
          </div>
          <div className="market-selector">
            {MARKETS.map((market) => (
              <label
                className={`market-option ${markets.includes(market.code) ? "market-option-selected" : ""}`}
                key={market.code}
              >
                <input
                  type="checkbox"
                  checked={markets.includes(market.code)}
                  disabled={running}
                  onChange={() => toggleMarket(market.code)}
                />
                <span>{market.code}</span>
                <strong>{market.name}</strong>
                <small>{market.storeId}</small>
              </label>
            ))}
          </div>
          <button
            className="clean-button"
            disabled={!session || running || markets.length === 0}
            onClick={() => setPendingOperation("CLEAN")}
          >
            LANZAR CLEAN / {markets.length || "00"} MERCADOS
          </button>
        </div>

        <aside className="action-log" aria-labelledby="action-log-title">
          <header>
            <div>
              <span>03 / LIVE</span>
              <h2 id="action-log-title">Log de acciones</h2>
            </div>
            <strong
              className={`log-status log-status-${session?.status.toLowerCase() ?? "loading"}`}
            >
              {session?.status ?? "CARGANDO"}
            </strong>
          </header>
          <div className="log-lines" ref={logRef} role="log" aria-live="polite">
            {session?.logs.map((entry) => (
              <div
                className={`log-line log-${entry.level.toLowerCase()}`}
                key={entry.sequence}
              >
                <time>
                  {new Date(entry.timestamp).toLocaleTimeString("es-ES", {
                    hour12: false,
                  })}
                </time>
                <span>{entry.level}</span>
                <p>{entry.message}</p>
              </div>
            ))}
            {!session && !error && <p className="log-empty">Creando sesión…</p>}
          </div>
          <footer>
            <span>ARCHIVO DE SESIÓN</span>
            <code>
              {session?.logDirectory ??
                "Se creará al iniciar la primera operación"}
            </code>
          </footer>
        </aside>
      </section>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>DESCUADRE GRIDS</span>
        <span>2026</span>
      </div>

      <ConfirmDialog
        open={pendingOperation !== null}
        eyebrow="Operación de mantenimiento"
        title={
          pendingOperation === "CUADRE"
            ? "¿Ejecutar el cuadre de grids?"
            : `¿Limpiar ${markets.length} mercado${markets.length === 1 ? "" : "s"}?`
        }
        description={
          pendingOperation === "CUADRE"
            ? "Se actualizarán datos en Aurora y se reindexarán los productos y grupos afectados."
            : "Se ejecutará primero clean-product-index y después clean-group-index para cada mercado seleccionado."
        }
        confirmLabel={
          pendingOperation === "CUADRE" ? "Ejecutar cuadre" : "Lanzar clean"
        }
        destructive
        onCancel={() => setPendingOperation(null)}
        onConfirm={() => {
          if (pendingOperation) void run(pendingOperation);
        }}
      />
    </main>
  );
}

function CountCard({
  code,
  title,
  value,
}: {
  code: string;
  title: string;
  value?: number;
}) {
  return (
    <article className="grid-count-card">
      <span>{code}</span>
      <strong className={value && value > 0 ? "count-alert" : ""}>
        {value == null ? "···" : value.toLocaleString("es-ES")}
      </strong>
      <small>{title}</small>
    </article>
  );
}
