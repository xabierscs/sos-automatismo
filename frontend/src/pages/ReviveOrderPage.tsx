import { useEffect, useState } from "react";
import type { FormEvent } from "react";
import {
  analyzeOrders,
  getRepaymentLinkExecution,
  getReviveExecution,
  startRepaymentLinks,
  startReviveOrders,
  type AnalyzeOrdersResponse,
  type OrderAnalysis,
  type RepaymentLinkExecution,
  type ReviveOrderExecution,
} from "../api/orders";
import { ConfirmDialog } from "../components/ConfirmDialog";

function parseOrderIds(value: string) {
  return [
    ...new Set(
      value
        .split(/[\s,;\[\]"]+/)
        .map((id) => id.trim())
        .filter(Boolean),
    ),
  ];
}

function DataPoint({
  label,
  value,
}: {
  label: string;
  value: string | number | null;
}) {
  return (
    <div className="order-data">
      <span>{label}</span>
      <strong>{value ?? "—"}</strong>
    </div>
  );
}

function OrderCard({
  order,
  selected,
  onSelect,
  repaymentLink,
  onCopyLink,
}: {
  order: OrderAnalysis;
  selected: boolean;
  onSelect: () => void;
  repaymentLink?: string;
  onCopyLink: (link: string) => void;
}) {
  if (order.status === "ERROR") {
    return (
      <article className="order-result order-result-error">
        <header>
          <div>
            <span>PEDIDO</span>
            <h3>{order.orderId}</h3>
          </div>
          <span className="result-state">ERROR</span>
        </header>
        <p className="order-error">{order.error}</p>
      </article>
    );
  }
  return (
    <article
      className={`order-result order-result-selectable${selected ? " order-result-selected" : ""}`}
      onClick={onSelect}
    >
      <header>
        <div className="order-title-block">
          <label
            className="order-selector"
            onClick={(event) => event.stopPropagation()}
          >
            <input
              type="checkbox"
              checked={selected}
              onChange={onSelect}
              aria-label={`Seleccionar pedido ${order.orderId}`}
            />
            <i aria-hidden="true" />
          </label>
          <div>
            <span>PEDIDO</span>
            <h3>{order.orderId}</h3>
          </div>
        </div>
        <span className="result-state result-state-ok">
          {order.externalStatus ?? "OK"}
        </span>
      </header>
      <div className="order-highlight">
        <div>
          <span>MERCADO</span>
          <strong>{order.market}</strong>
          <small>Store {order.storeId}</small>
        </div>
        <div>
          <span>TOTAL EXPEDICIÓN</span>
          <strong>{order.totalExpedicion ?? "—"}</strong>
        </div>
        <div className={order.enviarCorreo ? "mail-alert" : ""}>
          <span>ENVIAR CORREO</span>
          <strong>{order.enviarCorreo ? "SÍ" : "NO"}</strong>
        </div>
      </div>
      <div className="order-data-grid">
        <DataPoint label="GROUP ID" value={order.groupId} />
        <DataPoint label="CREACIÓN (UTC)" value={order.fechaCreacion} />
        <DataPoint label="CANCELACIÓN (UTC)" value={order.fechaCancelacion} />
        <DataPoint label="CANCELACIÓN MOTIVO" value={order.cancelacionReason} />
      </div>
      <footer>
        <div className="order-footer-links">
          {order.tracking ? (
            <a
              href={order.tracking}
              target="_blank"
              rel="noreferrer"
              onClick={(event) => event.stopPropagation()}
            >
              ABRIR TRACKING ↗
            </a>
          ) : (
            <span>SIN TRACKING</span>
          )}
          {repaymentLink && (
            <div
              className="repayment-link"
              onClick={(event) => event.stopPropagation()}
            >
              <span>LINK REPAGO:</span>
              <a
                className="repayment-link-value"
                href={repaymentLink}
                target="_blank"
                rel="noreferrer"
              >
                {repaymentLink} ↗
              </a>
              <button
                type="button"
                aria-label={`Copiar link de repago del pedido ${order.orderId}`}
                onClick={() => onCopyLink(repaymentLink)}
              >
                <svg aria-hidden="true" viewBox="0 0 24 24">
                  <rect x="8" y="8" width="11" height="11" rx="1" />
                  <path d="M16 8V5H5v11h3" />
                </svg>
              </button>
            </div>
          )}
        </div>
      </footer>
    </article>
  );
}

export function ReviveOrderPage() {
  const [input, setInput] = useState("");
  const [result, setResult] = useState<AnalyzeOrdersResponse | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);
  const [selectedOrders, setSelectedOrders] = useState<Set<string>>(new Set());
  const [actionNotice, setActionNotice] = useState("");
  const [pendingOrderIds, setPendingOrderIds] = useState<string[] | null>(null);
  const [pendingRevive, setPendingRevive] = useState(false);
  const [reviveExecution, setReviveExecution] =
    useState<ReviveOrderExecution | null>(null);
  const [reviveNoticeClosed, setReviveNoticeClosed] = useState(false);
  const [pendingRepayment, setPendingRepayment] = useState(false);
  const [repaymentExecution, setRepaymentExecution] =
    useState<RepaymentLinkExecution | null>(null);
  const [repaymentNoticeClosed, setRepaymentNoticeClosed] = useState(false);
  const [repaymentLinks, setRepaymentLinks] = useState<Record<string, string>>(
    {},
  );
  const orderIds = parseOrderIds(input);
  const reviveActive =
    reviveExecution?.status === "PENDING" ||
    reviveExecution?.status === "RUNNING";
  const repaymentActive =
    repaymentExecution?.status === "PENDING" ||
    repaymentExecution?.status === "RUNNING";
  const operationActive = reviveActive || repaymentActive;

  useEffect(() => {
    if (!reviveActive || !reviveExecution) return;
    const timer = window.setInterval(async () => {
      try {
        setReviveExecution(await getReviveExecution(reviveExecution.id));
      } catch (reason) {
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo consultar el progreso",
        );
      }
    }, 800);
    return () => window.clearInterval(timer);
  }, [reviveActive, reviveExecution?.id]);

  useEffect(() => {
    if (!repaymentActive || !repaymentExecution) return;
    const timer = window.setInterval(async () => {
      try {
        setRepaymentExecution(
          await getRepaymentLinkExecution(repaymentExecution.id),
        );
      } catch (reason) {
        setError(
          reason instanceof Error
            ? reason.message
            : "No se pudo consultar el progreso",
        );
      }
    }, 800);
    return () => window.clearInterval(timer);
  }, [repaymentActive, repaymentExecution?.id]);

  useEffect(() => {
    const createdLinks = (repaymentExecution?.results ?? [])
      .filter(
        (item): item is typeof item & { repaymentLink: string } =>
          item.success && item.repaymentLink !== null,
      )
      .map((item) => [item.orderId, item.repaymentLink] as const);
    if (!createdLinks.length) return;
    setRepaymentLinks((current) => ({
      ...current,
      ...Object.fromEntries(createdLinks),
    }));
  }, [repaymentExecution]);

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!orderIds.length) {
      setError("Introduce al menos un pedido.");
      return;
    }
    if (!orderIds.every((id) => /^\d+$/.test(id))) {
      setError("Los pedidos deben contener solo números.");
      return;
    }
    setError("");
    setPendingOrderIds(orderIds);
  }

  async function confirmAnalysis() {
    if (!pendingOrderIds) return;
    const ids = pendingOrderIds;
    setPendingOrderIds(null);
    setLoading(true);
    setError("");
    setResult(null);
    setSelectedOrders(new Set());
    setActionNotice("");
    setRepaymentExecution(null);
    setRepaymentLinks({});
    try {
      setResult(await analyzeOrders(ids));
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudieron consultar los pedidos",
      );
    } finally {
      setLoading(false);
    }
  }

  const successful =
    result?.orders.filter((order) => order.status === "OK").length ?? 0;
  const selectableOrders =
    result?.orders.filter((order) => order.status === "OK") ?? [];
  const allSelected =
    selectableOrders.length > 0 &&
    selectedOrders.size === selectableOrders.length;

  function toggleOrder(orderId: string) {
    setSelectedOrders((current) => {
      const next = new Set(current);
      if (next.has(orderId)) next.delete(orderId);
      else next.add(orderId);
      return next;
    });
    setActionNotice("");
  }

  function toggleAll() {
    setSelectedOrders(
      allSelected
        ? new Set()
        : new Set(selectableOrders.map((order) => order.orderId)),
    );
    setActionNotice("");
  }

  async function createRepaymentLinks() {
    setPendingRepayment(false);
    setError("");
    setRepaymentNoticeClosed(false);
    const orders = selectableOrders
      .filter(
        (
          order,
        ): order is OrderAnalysis & {
          storeId: number;
          totalExpedicionRaw: NonNullable<OrderAnalysis["totalExpedicionRaw"]>;
        } =>
          selectedOrders.has(order.orderId) &&
          order.storeId !== null &&
          order.totalExpedicionRaw !== null,
      )
      .map(({ orderId, storeId, totalExpedicionRaw }) => ({
        order: orderId,
        store: storeId,
        price_data: totalExpedicionRaw,
      }));
    if (orders.length !== selectedOrders.size) {
      setError(
        "Todos los pedidos seleccionados deben tener importe y mercado Stripe.",
      );
      return;
    }
    try {
      setRepaymentExecution(await startRepaymentLinks(orders));
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo iniciar el proceso",
      );
    }
  }

  async function copyRepaymentLink(link: string) {
    try {
      await navigator.clipboard.writeText(link);
      setActionNotice("Link de repago copiado al portapapeles.");
    } catch {
      setError("No se pudo copiar el link de repago.");
    }
  }

  async function reviveOrders() {
    setPendingRevive(false);
    setError("");
    setReviveNoticeClosed(false);
    const orders = selectableOrders
      .filter(
        (order): order is OrderAnalysis & { storeId: number } =>
          selectedOrders.has(order.orderId) && order.storeId !== null,
      )
      .map(({ orderId, storeId }) => ({ orderId, storeId }));
    try {
      setReviveExecution(await startReviveOrders(orders));
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : "No se pudo iniciar el proceso",
      );
    }
  }
  return (
    <main className="task-page">
      <nav className="topbar">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <a className="home-link" href="/home">
          ← VOLVER A HOME
        </a>
      </nav>
      <header className="task-hero">
        <div>
          <span className="eyebrow">Tarea operativa / 01</span>
          <h1>
            Revivir
            <br />
            Pedido.
          </h1>
        </div>
        <p>
          Consulta la información operativa antes de continuar con la
          recuperación de uno o varios pedidos.
        </p>
      </header>

      <section className="order-workspace">
        <form className="order-form" onSubmit={(event) => void submit(event)}>
          <label htmlFor="order-list">LISTA DE PEDIDOS</label>
          <textarea
            id="order-list"
            value={input}
            onChange={(event) => setInput(event.target.value)}
            placeholder={"110000000443276\n110000000000360"}
            rows={8}
          />
          <div className="form-meta">
            <span>Separados por salto de línea, coma o espacio.</span>
            <strong>{String(orderIds.length).padStart(2, "0")} PEDIDOS</strong>
          </div>
          <button type="submit" disabled={loading || !orderIds.length}>
            {loading ? "CONSULTANDO…" : "CONFIRMAR CONSULTA"}
          </button>
        </form>
        <aside className="task-notes">
          <span>INFORMACIÓN</span>
          <p>
            La consulta usa la sesión Aftersales almacenada en memoria. Si ha
            caducado, se renueva una vez y se reintenta automáticamente.
          </p>
          <p>
            Los pedidos seleccionados se procesan de uno en uno y no se inicia
            el siguiente hasta finalizar el anterior.
          </p>
        </aside>
      </section>

      {error && (
        <div className="error-banner" role="alert">
          {error}
        </div>
      )}
      {result && (
        <section className="results-section">
          <div className="results-summary">
            <div>
              <span>RESULTADOS</span>
              <strong>{result.count}</strong>
            </div>
            <div>
              <span>CORRECTOS</span>
              <strong>{successful}</strong>
            </div>
            <div>
              <span>ERRORES</span>
              <strong>{result.count - successful}</strong>
            </div>
            <div>
              <span>SESIÓN RENOVADA</span>
              <strong>{result.sessionRenewed ? "SÍ" : "NO"}</strong>
            </div>
          </div>
          <div className="selection-toolbar">
            <div>
              <span>SELECCIÓN</span>
              <strong>
                {String(selectedOrders.size).padStart(2, "0")} /{" "}
                {String(selectableOrders.length).padStart(2, "0")}
              </strong>
            </div>
            <button className="secondary" type="button" onClick={toggleAll}>
              {allSelected ? "DESELECCIONAR TODOS" : "SELECCIONAR TODOS"}
            </button>
          </div>
          <div className="orders-list">
            {result.orders.map((order) => (
              <OrderCard
                key={order.orderId}
                order={order}
                selected={selectedOrders.has(order.orderId)}
                onSelect={() => toggleOrder(order.orderId)}
                repaymentLink={repaymentLinks[order.orderId]}
                onCopyLink={(link) => void copyRepaymentLink(link)}
              />
            ))}
          </div>
        </section>
      )}
      {actionNotice && (
        <aside className="selection-notice" role="status">
          <span>{actionNotice}</span>
          <button
            type="button"
            aria-label="Cerrar aviso"
            onClick={() => setActionNotice("")}
          >
            ×
          </button>
        </aside>
      )}
      {result && (
        <div
          className={`bulk-action-bar${selectedOrders.size ? " bulk-action-bar-active" : ""}`}
        >
          <div>
            <span>PEDIDOS SELECCIONADOS</span>
            <strong>{String(selectedOrders.size).padStart(2, "0")}</strong>
          </div>
          <div className="bulk-actions">
            <button
              className="secondary"
              type="button"
              disabled={!selectedOrders.size || operationActive}
              onClick={() => setPendingRepayment(true)}
            >
              CREAR LINK REPAGO
            </button>
            <button
              type="button"
              disabled={!selectedOrders.size || operationActive}
              onClick={() => setPendingRevive(true)}
            >
              REVIVIR
            </button>
          </div>
        </div>
      )}
      <div className="page-footer">
        <span>SOS AUTOMATISMO</span>
        <span>REVIVIR PEDIDO</span>
        <a href="/home">HOME</a>
      </div>
      <ConfirmDialog
        open={pendingOrderIds !== null}
        eyebrow="Consulta Aftersales"
        title={`¿Analizar ${pendingOrderIds?.length ?? 0} pedido(s)?`}
        description="Se consultará la información operativa y el tracking de los pedidos indicados. Esta acción no modifica su estado."
        confirmLabel="Consultar pedidos"
        onCancel={() => setPendingOrderIds(null)}
        onConfirm={() => void confirmAnalysis()}
      />
      <ConfirmDialog
        open={pendingRepayment}
        eyebrow="Crear link de repago"
        title={`¿Crear link para ${selectedOrders.size} pedido(s)?`}
        description="Se crearán en Stripe el producto, precio y link de pago de un solo uso para cada pedido, de forma secuencial."
        confirmLabel="Crear links"
        onCancel={() => setPendingRepayment(false)}
        onConfirm={() => void createRepaymentLinks()}
      />
      <ConfirmDialog
        open={pendingRevive}
        eyebrow="Revivir pedidos"
        title={`¿Revivir ${selectedOrders.size} pedido(s)?`}
        description="Se actualizará el tracking, se revivirá y se sincronizará cada pedido de forma secuencial. El proceso no se podrá cancelar una vez iniciado."
        confirmLabel="Revivir pedidos"
        destructive
        onCancel={() => setPendingRevive(false)}
        onConfirm={() => void reviveOrders()}
      />
      {reviveExecution && !reviveNoticeClosed && (
        <ReviveProgress
          execution={reviveExecution}
          onClose={() => setReviveNoticeClosed(true)}
        />
      )}
      {repaymentExecution && !repaymentNoticeClosed && (
        <RepaymentProgress
          execution={repaymentExecution}
          onClose={() => setRepaymentNoticeClosed(true)}
        />
      )}
    </main>
  );
}

function RepaymentProgress({
  execution,
  onClose,
}: {
  execution: RepaymentLinkExecution;
  onClose: () => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  const errors = execution.results.filter((result) => !result.success);
  return (
    <aside
      className={`toast repayment-toast ${execution.status === "FAILED" || errors.length ? "toast-error" : ""}`}
      role="status"
      aria-live="polite"
    >
      <div className="toast-title">
        <strong>
          {running
            ? "CREANDO LINKS"
            : execution.status === "COMPLETED"
              ? "COMPLETADO"
              : "ERROR"}
        </strong>
        <span>
          {execution.percent == null ? "···" : `${execution.percent}%`}
        </span>
        {!running && (
          <button
            className="toast-close"
            type="button"
            aria-label="Cerrar progreso de links"
            onClick={onClose}
          >
            ×
          </button>
        )}
      </div>
      {running && (
        <div className="progress-track">
          <i style={{ width: `${execution.percent ?? 5}%` }} />
        </div>
      )}
      <span>{execution.stage.replaceAll("_", " ")}</span>
      <p>{execution.message}</p>
      <small>
        {execution.processed} / {execution.total} pedidos finalizados
      </small>
      {errors.map((result) => (
        <p className="revive-result-error" key={result.orderId}>
          {result.orderId}: {result.error}
        </p>
      ))}
    </aside>
  );
}

function ReviveProgress({
  execution,
  onClose,
}: {
  execution: ReviveOrderExecution;
  onClose: () => void;
}) {
  const running =
    execution.status === "PENDING" || execution.status === "RUNNING";
  const errors = execution.results.filter((result) => !result.success);
  return (
    <aside
      className={`toast ${execution.status === "FAILED" || errors.length ? "toast-error" : ""}`}
      role="status"
      aria-live="polite"
    >
      <div className="toast-title">
        <strong>
          {running
            ? "REVIVIENDO"
            : execution.status === "COMPLETED"
              ? "COMPLETADO"
              : "ERROR"}
        </strong>
        <span>
          {execution.percent == null ? "···" : `${execution.percent}%`}
        </span>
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
      {running && (
        <div className="progress-track">
          <i style={{ width: `${execution.percent ?? 5}%` }} />
        </div>
      )}
      <span>{execution.stage.replaceAll("_", " ")}</span>
      <p>{execution.message}</p>
      <small>
        {execution.processed} / {execution.total} pedidos finalizados
      </small>
      {errors.map((result) => (
        <p className="revive-result-error" key={result.orderId}>
          {result.orderId}: {result.error}
        </p>
      ))}
    </aside>
  );
}
