export interface OrderAmount {
  value: number;
  currency: string | null;
  exponent: number;
}
export interface OrderAnalysis {
  orderId: string;
  status: "OK" | "ERROR";
  error: string | null;
  groupId: string | null;
  market: string | null;
  storeId: number | null;
  externalStatus: string | null;
  fechaCreacion: string | null;
  fechaCancelacion: string | null;
  cancelacionReason: string | null;
  enviarCorreo: boolean;
  totalExpedicion: string | null;
  totalExpedicionRaw: OrderAmount | null;
  tracking: string | null;
}
export interface AnalyzeOrdersResponse {
  count: number;
  sessionRenewed: boolean;
  orders: OrderAnalysis[];
}
export type ReviveExecutionStatus =
  "PENDING" | "RUNNING" | "COMPLETED" | "FAILED";
export interface ReviveOrderResult {
  orderId: string;
  storeId: number;
  success: boolean;
  error: string | null;
}
export interface ReviveOrderExecution {
  id: string;
  status: ReviveExecutionStatus;
  stage: string;
  message: string;
  total: number;
  processed: number;
  percent: number | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  results: ReviveOrderResult[];
}
export interface RepaymentLinkResult {
  orderId: string;
  storeId: number;
  success: boolean;
  repaymentLink: string | null;
  error: string | null;
}
export interface RepaymentLinkExecution {
  id: string;
  status: ReviveExecutionStatus;
  stage: string;
  message: string;
  total: number;
  processed: number;
  percent: number | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  results: RepaymentLinkResult[];
}

export async function analyzeOrders(
  orderIds: string[],
): Promise<AnalyzeOrdersResponse> {
  const response = await fetch("/api/aftersales/orders/analyze", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ lista_pedidos: orderIds }),
  });
  if (!response.ok) {
    const body = await response.json().catch(() => null);
    throw new Error(
      body?.message ??
        `No se pudieron consultar los pedidos (${response.status})`,
    );
  }
  return response.json() as Promise<AnalyzeOrdersResponse>;
}

async function readReviveResponse(
  response: Response,
): Promise<ReviveOrderExecution> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "No se pudo procesar la operación");
  }
  return response.json() as Promise<ReviveOrderExecution>;
}

export async function startReviveOrders(
  orders: Array<{ orderId: string; storeId: number }>,
): Promise<ReviveOrderExecution> {
  return readReviveResponse(
    await fetch("/api/aftersales/orders/revive-executions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ orders }),
    }),
  );
}

export async function getReviveExecution(
  id: string,
): Promise<ReviveOrderExecution> {
  return readReviveResponse(
    await fetch(`/api/aftersales/orders/revive-executions/${id}`),
  );
}

async function readRepaymentResponse(
  response: Response,
): Promise<RepaymentLinkExecution> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "No se pudo crear el link de repago");
  }
  return response.json() as Promise<RepaymentLinkExecution>;
}

export async function startRepaymentLinks(
  orders: Array<{
    order: string;
    store: number;
    price_data: OrderAmount;
  }>,
): Promise<RepaymentLinkExecution> {
  return readRepaymentResponse(
    await fetch("/api/aftersales/orders/repayment-link-executions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ orders }),
    }),
  );
}

export async function getRepaymentLinkExecution(
  id: string,
): Promise<RepaymentLinkExecution> {
  return readRepaymentResponse(
    await fetch(`/api/aftersales/orders/repayment-link-executions/${id}`),
  );
}
