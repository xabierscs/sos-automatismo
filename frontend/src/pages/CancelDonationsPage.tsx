import { useEffect, useState } from "react";
import {
  getDonationCancellation,
  inspectDonations,
  reviewDonationCredit,
  startDonationCancellation,
  stopDonationCancellation,
  updateDonationCredit,
  type CreditReview,
  type DonationExecution,
  type DonationOrder,
} from "../api/donations";
import { ConfirmDialog } from "../components/ConfirmDialog";

export function CancelDonationsPage() {
  const [input, setInput] = useState("");
  const [orders, setOrders] = useState<DonationOrder[]>([]);
  const [selected, setSelected] = useState<Set<string>>(new Set());
  const [execution, setExecution] = useState<DonationExecution | null>(null);
  const [loading, setLoading] = useState(false);
  const [inspectionProgress, setInspectionProgress] = useState<{
    current: number;
    total: number;
    orderId: string;
  } | null>(null);
  const [confirming, setConfirming] = useState(false);
  const [toastClosed, setToastClosed] = useState(false);
  const [error, setError] = useState("");
  const [creditReviews, setCreditReviews] = useState<
    Record<string, CreditReview>
  >({});
  const [creditAction, setCreditAction] = useState("");
  const active =
    execution?.status === "PENDING" || execution?.status === "RUNNING";
  const selectableOrders = orders.filter((order) => !cancellationLocked(order));
  const allSelected =
    selectableOrders.length > 0 && selected.size === selectableOrders.length;

  useEffect(() => {
    if (!active || !execution) return;
    const timer = window.setInterval(async () => {
      try {
        const next = await getDonationCancellation(execution.id);
        setExecution(next);
        if (next.status !== "PENDING" && next.status !== "RUNNING") {
          window.clearInterval(timer);
          await refreshOrders(orders.map((order) => order.orderId));
        }
      } catch (reason) {
        setError(message(reason, "No se pudo consultar el progreso"));
      }
    }, 1000);
    return () => window.clearInterval(timer);
  }, [active, execution?.id]);

  async function refreshOrders(ids: string[]) {
    setLoading(true);
    setSelected(new Set());
    setCreditReviews({});
    try {
      const refreshed: DonationOrder[] = [];
      for (let index = 0; index < ids.length; index++) {
        setInspectionProgress({
          current: index + 1,
          total: ids.length,
          orderId: ids[index],
        });
        const [order] = await inspectDonations([ids[index]]);
        if (order) {
          refreshed.push(order);
          setOrders([...refreshed]);
        }
      }
    } catch (reason) {
      setError(
        message(
          reason,
          "La operación terminó, pero no se pudo refrescar el resultado final",
        ),
      );
    } finally {
      setLoading(false);
      setInspectionProgress(null);
    }
  }

  async function inspect() {
    const ids = parseIds(input);
    if (!ids.length) {
      setError("Introduce al menos un ORDER_ID");
      return;
    }
    setLoading(true);
    setError("");
    setExecution(null);
    setOrders([]);
    setSelected(new Set());
    setCreditReviews({});
    try {
      const result: DonationOrder[] = [];
      for (let index = 0; index < ids.length; index++) {
        setInspectionProgress({
          current: index + 1,
          total: ids.length,
          orderId: ids[index],
        });
        const [order] = await inspectDonations([ids[index]]);
        if (order) {
          result.push(order);
          setOrders([...result]);
        }
      }
    } catch (reason) {
      setError(message(reason, "No se pudieron consultar las donaciones"));
    } finally {
      setLoading(false);
      setInspectionProgress(null);
    }
  }

  async function start() {
    setConfirming(false);
    setError("");
    setToastClosed(false);
    try {
      setExecution(
        await startDonationCancellation(
          orders
            .filter((order) => selected.has(order.orderId))
            .map((order) => order.orderId),
        ),
      );
    } catch (reason) {
      setError(message(reason, "No se pudo iniciar la cancelación"));
    }
  }

  function toggle(orderId: string) {
    if (active) return;
    const order = orders.find((item) => item.orderId === orderId);
    if (order && cancellationLocked(order)) return;
    setSelected((current) => {
      const next = new Set(current);
      if (next.has(orderId)) next.delete(orderId);
      else next.add(orderId);
      return next;
    });
  }

  function toggleAll() {
    if (active) return;
    setSelected(
      allSelected
        ? new Set()
        : new Set(
            orders
              .filter((order) => !cancellationLocked(order))
              .map((order) => order.orderId),
          ),
    );
  }

  async function reviewCredit(orderId: string) {
    setCreditAction(orderId);
    setError("");
    try {
      const review = await reviewDonationCredit(orderId);
      setCreditReviews((current) => ({ ...current, [orderId]: review }));
    } catch (reason) {
      setError(message(reason, "No se pudo revisar el crédito"));
    } finally {
      setCreditAction("");
    }
  }

  async function updateCredit(orderId: string) {
    const review = creditReviews[orderId];
    if (!review) return;
    setCreditAction(orderId);
    setError("");
    try {
      const cancellation = await updateDonationCredit(review);
      setOrders((current) =>
        current.map((order) =>
          order.orderId === orderId ? { ...order, cancellation } : order,
        ),
      );
      setCreditReviews((current) => {
        const next = { ...current };
        delete next[orderId];
        return next;
      });
    } catch (reason) {
      setError(message(reason, "No se pudo actualizar el crédito"));
    } finally {
      setCreditAction("");
    }
  }

  return (
    <main>
      <nav className="topbar" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>TAREAS OPERATIVAS / DONATE</span>
          <a className="home-link" href="/home">
            ← HOME
          </a>
        </div>
      </nav>
      <header className="task-hero donations-hero">
        <div>
          <span className="eyebrow">Cancelación secuencial</span>
          <h1>
            Cancelar
            <br />
            donaciones.
          </h1>
        </div>
        <p>
          Procesa cada pedido en orden, espera la creación de su crédito y no
          avanza hasta verificar el estado <b>COMPLETED</b>.
        </p>
      </header>

      <section
        className="donations-workspace"
        aria-labelledby="donations-title"
      >
        <div className="donations-input">
          <span className="operation-code">OPS-04 / DONATE ONLINE</span>
          <h2 id="donations-title">Pedidos a cancelar</h2>
          <p>
            Un ID por línea o separados por espacios, comas o corchetes. El
            orden introducido será el orden de ejecución.
          </p>
          <textarea
            aria-label="IDs de pedidos"
            value={input}
            onChange={(event) => setInput(event.target.value)}
            placeholder="111200000007364&#10;111200000007715"
            rows={7}
            disabled={active}
          />
          <button onClick={() => void inspect()} disabled={loading || active}>
            {loading ? "CONSULTANDO..." : "CONSULTAR PEDIDOS"}
          </button>
        </div>
        <aside className="donations-guide">
          <span>SECUENCIA DE CONTROL</span>
          <ol>
            <li>
              <b>01</b> Consulta Donate
            </li>
            <li>
              <b>02</b> Cancelación API
            </li>
            <li>
              <b>03</b> Espera de creditId
            </li>
            <li>
              <b>04</b> Crédito COMPLETED
            </li>
          </ol>
        </aside>
      </section>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      {orders.length > 0 && (
        <section
          className="donation-results"
          aria-label="Donaciones encontradas"
        >
          <div className="section-heading">
            <span>02</span>
            <h2>VALIDACIÓN PREVIA</h2>
            <span>
              {selected.size} / {orders.length} SELECCIONADOS
            </span>
          </div>
          <div className="selection-toolbar">
            <div>
              <span>SELECCIÓN</span>
              <strong>
                {String(selected.size).padStart(2, "0")} /{" "}
                {String(orders.length).padStart(2, "0")}
              </strong>
            </div>
            <button
              className="secondary"
              type="button"
              onClick={toggleAll}
              disabled={active}
            >
              {allSelected ? "DESELECCIONAR TODOS" : "SELECCIONAR TODOS"}
            </button>
          </div>
          <div className="donation-list">
            {orders.map((order, index) => {
              const result = execution?.results.find(
                (item) => item.orderId === order.orderId,
              );
              const current =
                execution?.currentOrderId === order.orderId && active;
              const persisted = order.cancellation;
              const review = creditReviews[order.orderId];
              const completedPreviously =
                persisted?.operationStatus === "COMPLETED";
              const reviewPending =
                persisted?.operationStatus === "REVIEW_REQUIRED";
              const canReview = reviewPending && !!persisted?.creditId;
              const externalCredit = !persisted && !!order.creditId;
              return (
                <article
                  className={`donation-card${active ? "" : " donation-card-selectable"}${selected.has(order.orderId) ? " donation-card-selected" : ""}${current ? " donation-current" : ""}`}
                  key={order.orderId}
                  onClick={() => toggle(order.orderId)}
                >
                  <label
                    className="donation-select"
                    onClick={(event) => event.stopPropagation()}
                  >
                    <input
                      type="checkbox"
                      checked={selected.has(order.orderId)}
                      onChange={() => toggle(order.orderId)}
                      disabled={active || cancellationLocked(order)}
                      aria-label={`Seleccionar donación ${order.orderId}`}
                    />
                    <span>{String(index + 1).padStart(2, "0")}</span>
                  </label>
                  <div className="donation-main">
                    <span>ORDER ID</span>
                    <strong>{order.orderId}</strong>
                  </div>
                  <dl>
                    <div>
                      <dt>STORE</dt>
                      <dd>{order.storeId || "-"}</dd>
                    </div>
                    <div>
                      <dt>ESTADO</dt>
                      <dd>{order.status || "-"}</dd>
                    </div>
                    <div>
                      <dt>MERCADO</dt>
                      <dd>{order.marketIso || "-"}</dd>
                    </div>
                    <div>
                      <dt>TIPO</dt>
                      <dd>{order.donationType || "-"}</dd>
                    </div>
                    <div>
                      <dt>CREADA</dt>
                      <dd>{formatDate(order.createdDate)}</dd>
                    </div>
                    <div>
                      <dt>ACTUALIZADA</dt>
                      <dd>{formatDate(order.updatedDate)}</dd>
                    </div>
                    <div>
                      <dt>CREDIT ID</dt>
                      <dd>{result?.creditId ?? order.creditId ?? "-"}</dd>
                    </div>
                    <div>
                      <dt>CREDIT STATUS</dt>
                      <dd>
                        {result?.creditStatus ??
                          review?.creditStatus ??
                          persisted?.creditStatus ??
                          (current ? execution?.currentCreditStatus : null) ??
                          "-"}
                      </dd>
                    </div>
                  </dl>
                  <div
                    className={`donation-state ${result?.success || completedPreviously || externalCredit ? "state-complete" : current ? "state-running" : reviewPending ? "state-review" : ""}`}
                  >
                    {result?.success
                      ? "COMPLETADO"
                      : completedPreviously
                        ? "YA DEVUELTO"
                        : externalCredit
                          ? "DEVOLUCIÓN DETECTADA"
                          : current
                            ? stage(execution.stage)
                            : reviewPending
                              ? canReview
                                ? "REVISAR CRÉDITO"
                                : "ESPERANDO CREDIT ID"
                              : "SIN PROCESAR"}
                  </div>
                  {persisted && (
                    <div
                      className="donation-history"
                      onClick={(event) => event.stopPropagation()}
                    >
                      <span>HISTÓRICO DE ESTA HERRAMIENTA</span>
                      <p>{persisted.message}</p>
                      <small>
                        Última actualización: {formatDate(persisted.updatedAt)}
                      </small>
                      {review && (
                        <strong>
                          Resultado revisado:{" "}
                          {review.creditStatus || "SIN ESTADO"}
                        </strong>
                      )}
                      {canReview && (
                        <div className="donation-credit-actions">
                          <button
                            type="button"
                            className="secondary"
                            disabled={creditAction === order.orderId}
                            onClick={() => void reviewCredit(order.orderId)}
                          >
                            REVISAR CREDIT
                          </button>
                          <button
                            type="button"
                            disabled={!review || creditAction === order.orderId}
                            onClick={() => void updateCredit(order.orderId)}
                          >
                            UPDATE CREDIT
                          </button>
                        </div>
                      )}
                    </div>
                  )}
                </article>
              );
            })}
          </div>
          <div className="donation-action-bar">
            <span>
              <b>{selected.size}</b> donaciones se procesarán secuencialmente
            </span>
            <button
              disabled={!selected.size || active}
              onClick={() => setConfirming(true)}
            >
              {active ? "CANCELACIÓN EN CURSO" : "CANCELAR SELECCIONADAS"}
            </button>
          </div>
        </section>
      )}

      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>CANCELAR DONACIONES</span>
        <span>2026</span>
      </div>
      <ConfirmDialog
        open={confirming}
        eyebrow="Operación irreversible"
        title={`¿Cancelar ${selected.size} donación${selected.size === 1 ? "" : "es"}?`}
        description="Se respetará el orden y cada pedido deberá completar todas las validaciones antes de avanzar al siguiente."
        confirmLabel="Iniciar cancelación"
        destructive
        onCancel={() => setConfirming(false)}
        onConfirm={() => void start()}
      />
      {execution && !toastClosed && (
        <DonationProgress
          execution={execution}
          onClose={() => setToastClosed(true)}
          onStop={() =>
            void stopDonationCancellation(execution.id)
              .then(setExecution)
              .catch((reason) =>
                setError(message(reason, "No se pudo detener")),
              )
          }
        />
      )}
      {loading && inspectionProgress && (
        <InspectionProgress progress={inspectionProgress} />
      )}
    </main>
  );
}

function InspectionProgress({
  progress,
}: {
  progress: { current: number; total: number; orderId: string };
}) {
  const percent = Math.round(((progress.current - 1) / progress.total) * 100);
  return (
    <aside
      className="toast donation-inspection-progress"
      role="status"
      aria-live="polite"
    >
      <div className="toast-title">
        <strong>CONSULTANDO DONACIONES</strong>
        <span>{percent}%</span>
      </div>
      <div className="progress-track">
        <i style={{ width: `${percent}%` }} />
      </div>
      <span>
        PEDIDO {progress.current} DE {progress.total}
      </span>
      <p>{progress.orderId}</p>
      <small>Esperando respuesta de Donate...</small>
    </aside>
  );
}

function DonationProgress({
  execution,
  onClose,
  onStop,
}: {
  execution: DonationExecution;
  onClose: () => void;
  onStop: () => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  return (
    <aside
      className={`toast donation-progress ${execution.status === "FAILED" ? "toast-error" : ""}`}
      role="status"
      aria-live="polite"
    >
      <div className="toast-title">
        <strong>{running ? "PROCESANDO" : execution.status}</strong>
        <span>{execution.percent}%</span>
        {!running && (
          <button
            className="toast-close"
            type="button"
            aria-label="Cerrar progreso"
            onClick={onClose}
          >
            ×
          </button>
        )}
      </div>
      <div className="progress-track">
        <i style={{ width: `${execution.percent}%` }} />
      </div>
      <span>
        PEDIDO {Math.min(execution.processed + 1, execution.total)} DE{" "}
        {execution.total}
      </span>
      <p>{execution.message}</p>
      <div className="donation-progress-data">
        <span>
          ORDER ID <b>{execution.currentOrderId ?? "-"}</b>
        </span>
        <span>
          CREDIT ID <b>{execution.currentCreditId ?? "-"}</b>
        </span>
        <span>
          CREDIT STATUS <b>{execution.currentCreditStatus ?? "-"}</b>
        </span>
      </div>
      <div className="donation-progress-steps">
        <span className={stepState(execution.stage, 0)}>Consulta</span>
        <span className={stepState(execution.stage, 1)}>Cancelación</span>
        <span className={stepState(execution.stage, 2)}>Credit ID</span>
        <span className={stepState(execution.stage, 3)}>Crédito</span>
      </div>
      {execution.results.length > 0 && (
        <small>{execution.results.length} pedido(s) verificado(s)</small>
      )}
      {running && (
        <button className="donation-stop" type="button" onClick={onStop}>
          DETENER DESPUÉS DE LA PETICIÓN ACTUAL
        </button>
      )}
    </aside>
  );
}

function parseIds(value: string) {
  return [
    ...new Set(
      value
        .split(/[\s,;\[\]"]+/)
        .map((item) => item.trim())
        .filter(Boolean),
    ),
  ];
}
function cancellationLocked(order: DonationOrder) {
  const cancellation = order.cancellation;
  return (
    !!order.creditId ||
    (!!cancellation &&
      (cancellation.operationStatus === "COMPLETED" ||
        cancellation.operationStatus === "REVIEW_REQUIRED" ||
        !!cancellation.cancellationAcceptedAt))
  );
}
function message(reason: unknown, fallback: string) {
  return reason instanceof Error ? reason.message : fallback;
}
function stage(value: string) {
  return value.replaceAll("_", " ");
}
function formatDate(value: string) {
  if (!value) return "-";
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) return value;
  return date.toLocaleString("es-ES", {
    dateStyle: "short",
    timeStyle: "short",
  });
}
function stepState(stageName: string, index: number) {
  const stages = [
    "DONATION_QUERY",
    "CANCELLATION",
    "CREDIT_ID_POLL",
    "CREDIT_STATUS_POLL",
    "ORDER_COMPLETED",
    "COMPLETED",
  ];
  const current = stages.indexOf(stageName);
  return current > index
    ? "step-complete"
    : current === index
      ? "step-active"
      : "";
}
