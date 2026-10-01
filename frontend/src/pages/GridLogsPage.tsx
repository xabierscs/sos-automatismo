import { useEffect, useState } from "react";
import {
  getOperationalLogs,
  type OperationalLogEntry,
  type OperationalLogFile,
} from "../api/logs";

type LogLevel = OperationalLogEntry["level"];
type LevelFilter = "ALL" | LogLevel;

export function GridLogsPage() {
  const [files, setFiles] = useState<OperationalLogFile[]>([]);
  const [selectedId, setSelectedId] = useState("");
  const [error, setError] = useState("");
  const [search, setSearch] = useState("");
  const [level, setLevel] = useState<LevelFilter>("ALL");
  const [loading, setLoading] = useState(true);
  const filteredFiles = files
    .map((file) => filterFile(file, search, level))
    .filter((file): file is OperationalLogFile => file !== null);
  const selected =
    filteredFiles.find((file) => file.id === selectedId) ?? filteredFiles[0];
  const totalEvents = files.reduce(
    (total, file) => total + file.logs.length,
    0,
  );
  const visibleEvents = filteredFiles.reduce(
    (total, file) => total + file.logs.length,
    0,
  );
  const levelCounts = countLevels(files);

  useEffect(() => {
    void getOperationalLogs()
      .then((result) => {
        setFiles(result);
        setSelectedId(result[0]?.id ?? "");
      })
      .catch((reason) =>
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudieron leer los logs",
        ),
      )
      .finally(() => setLoading(false));
  }, []);

  async function copyVisibleLogs() {
    if (!selected) return;
    await navigator.clipboard.writeText(
      selected.logs.map(formatLogEntry).join("\n"),
    );
  }

  return (
    <main>
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>SYSTEM / LOGS</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>

      <header className="logs-hero">
        <div>
          <span className="eyebrow">Observabilidad / archivo operativo</span>
          <h1>Explorador de logs</h1>
        </div>
        <p>
          Localiza una sesión, filtra el ruido y revisa cada evento con su marca
          temporal e identificadores completos.
        </p>
      </header>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}

      <section className="log-overview" aria-label="Resumen del archivo">
        <div>
          <strong>{files.length}</strong>
          <span>SESIONES</span>
        </div>
        <div>
          <strong>{totalEvents}</strong>
          <span>EVENTOS</span>
        </div>
        <div>
          <strong>{levelCounts.ERROR}</strong>
          <span>ERRORES</span>
        </div>
        <div>
          <strong>{levelCounts.WARN}</strong>
          <span>AVISOS</span>
        </div>
      </section>

      <div className="log-toolbar">
        <div className="log-search-field">
          <label htmlFor="log-search">BUSCAR EN LOS LOGS</label>
          <input
            id="log-search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Mensaje, fichero, operación o PRODUCT_ID:12345"
          />
        </div>
        <div className="log-level-filters" aria-label="Filtrar por nivel">
          {(["ALL", "INFO", "WARN", "ERROR"] as const).map((value) => (
            <button
              className={level === value ? "log-level-active" : ""}
              key={value}
              onClick={() => setLevel(value)}
              type="button"
            >
              {value === "ALL" ? "TODOS" : value}
            </button>
          ))}
        </div>
        <span className="log-visible-count">{visibleEvents} VISIBLES</span>
        {(search || level !== "ALL") && (
          <button
            className="secondary log-clear"
            onClick={() => {
              setSearch("");
              setLevel("ALL");
            }}
          >
            LIMPIAR
          </button>
        )}
      </div>

      <section className="log-browser" aria-label="Histórico de logs">
        <aside className="log-file-list">
          <header>
            <div>
              <span>01 / SESIONES</span>
              <small>Selecciona un fichero</small>
            </div>
            <strong>{String(filteredFiles.length).padStart(2, "0")}</strong>
          </header>
          <div className="log-session-scroll">
            {filteredFiles.map((file) => (
              <button
                className={file.id === selected?.id ? "log-file-selected" : ""}
                key={file.id}
                onClick={() => setSelectedId(file.id)}
              >
                <span>
                  {formatDate(file.date)} · {file.session}
                </span>
                <strong>{file.operation}</strong>
                <small>
                  {file.task} ·{" "}
                  {file.scopes.length ? file.scopes.join(" / ") : "SIN ÁMBITO"}
                </small>
                <em>{file.logs.length} eventos</em>
              </button>
            ))}
          </div>
          {loading && <p>Recuperando sesiones...</p>}
          {!loading && !filteredFiles.length && !error && (
            <p>
              {search || level !== "ALL"
                ? "No hay eventos con estos filtros."
                : "No hay operaciones registradas."}
            </p>
          )}
        </aside>

        <div className="log-detail">
          <header>
            <div>
              <span>02 / VISOR</span>
              <h2>{selected?.fileName ?? "Sin fichero seleccionado"}</h2>
              {selected && (
                <p>
                  {selected.task} · {selected.operation} ·{" "}
                  {formatDate(selected.date)} · {selected.session}
                </p>
              )}
            </div>
            <div className="log-detail-actions">
              <strong>{selected?.logs.length ?? 0} LÍNEAS</strong>
              <button
                type="button"
                onClick={() => void copyVisibleLogs()}
                disabled={!selected}
              >
                COPIAR LOG
              </button>
            </div>
          </header>
          <div className="log-lines historical-log" role="log">
            {selected?.logs.map((entry) => (
              <div
                className={`operational-log-row log-${entry.level.toLowerCase()}`}
                key={entry.sequence}
              >
                <span className="log-sequence">
                  {String(entry.sequence).padStart(3, "0")}
                </span>
                <time
                  dateTime={entry.timestamp}
                  title={formatFullTimestamp(entry.timestamp)}
                >
                  {formatTimestamp(entry.timestamp)}
                </time>
                <span className="log-level">{entry.level}</span>
                <div className="log-message">
                  <p>{entry.message}</p>
                  {Object.entries(entry.identifiers ?? {}).length > 0 && (
                    <div className="log-identifiers">
                      {Object.entries(entry.identifiers).map(
                        ([type, values]) => (
                          <span key={type}>
                            <b>{type}</b> {values.join(", ")}
                          </span>
                        ),
                      )}
                    </div>
                  )}
                </div>
              </div>
            ))}
            {selected && selected.logs.length === 0 && (
              <p className="log-empty">
                No hay eventos visibles en esta sesión.
              </p>
            )}
          </div>
        </div>
      </section>

      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>SYSTEM / LOGS</span>
        <span>2026</span>
      </div>
    </main>
  );
}

function filterFile(
  file: OperationalLogFile,
  rawSearch: string,
  level: LevelFilter,
) {
  const levelLogs = file.logs.filter(
    (entry) => level === "ALL" || entry.level === level,
  );
  const search = rawSearch.trim().toLowerCase();
  if (!search) return levelLogs.length ? { ...file, logs: levelLogs } : null;
  const fileText = [
    file.task,
    file.date,
    file.session,
    file.fileName,
    file.operation,
    ...file.scopes,
  ]
    .join(" ")
    .toLowerCase();
  const logs = fileText.includes(search)
    ? levelLogs
    : levelLogs.filter((entry) => matches(entry, search));
  return logs.length ? { ...file, logs } : null;
}

function matches(entry: OperationalLogEntry, rawSearch: string) {
  const search = rawSearch.trim().toLowerCase();
  if (!search) return true;
  const separator = search.indexOf(":");
  const requestedType = separator >= 0 ? search.slice(0, separator).trim() : "";
  const requestedValue =
    separator >= 0 ? search.slice(separator + 1).trim() : search;
  return (
    entry.message.toLowerCase().includes(search) ||
    entry.level.toLowerCase() === search ||
    entry.timestamp.toLowerCase().includes(search) ||
    Object.entries(entry.identifiers ?? {}).some(
      ([type, values]) =>
        (!requestedType || type.toLowerCase().includes(requestedType)) &&
        values.some((value) => value.toLowerCase().includes(requestedValue)),
    )
  );
}

function countLevels(files: OperationalLogFile[]) {
  const counts: Record<LogLevel, number> = { INFO: 0, WARN: 0, ERROR: 0 };
  files.forEach((file) => file.logs.forEach((entry) => counts[entry.level]++));
  return counts;
}

function formatTimestamp(value: string) {
  return new Date(value).toLocaleTimeString("es-ES", {
    hour12: false,
    hour: "2-digit",
    minute: "2-digit",
    second: "2-digit",
    fractionalSecondDigits: 3,
  });
}

function formatFullTimestamp(value: string) {
  return new Date(value).toLocaleString("es-ES", { hour12: false });
}

function formatLogEntry(entry: OperationalLogEntry) {
  const identifiers = Object.entries(entry.identifiers ?? {})
    .map(([type, values]) => `${type}=${values.join(",")}`)
    .join(" ");
  return `${entry.timestamp} ${entry.level.padEnd(5)} ${entry.message}${identifiers ? ` ${identifiers}` : ""}`;
}

function formatDate(value: string) {
  return `${value.slice(6, 8)}/${value.slice(4, 6)}/${value.slice(0, 4)}`;
}
