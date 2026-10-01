export type TecExecution = {
  id: string;
  status: "PENDING" | "RUNNING" | "COMPLETED" | "FAILED";
  stage: string;
  message: string;
  rows: number;
  percent: number | null;
  result: TecSummary | null;
};
export type TecSummary = {
  total: number;
  ok: number;
  mismatched: number;
  cases: Record<string, number>;
};
export type TecRow = {
  recordId: number;
  commentVersion: number;
  active: boolean;
  firstSeenAt: string;
  lastSeenAt: string;
  disappearedAt: string | null;
  orderId: string;
  comentario: string;
  orderStatus: string;
  caso: string;
  priority: number;
  mismatched: boolean;
  tracking: string;
  storeName: string;
  placedAt: string;
  windowEnd: string;
  groupOrderId: string;
  trackingNumber: string;
  inDropOff: string;
  collected: string;
  inDropPoint: string;
  delivered: string;
  cancelType: string;
  url: string;
};
export type TecRows = {
  items: TecRow[];
  total: number;
  filteredTotal: number;
  page: number;
  size: number;
  options: {
    stores: string[];
    statuses: string[];
    cases: string[];
    priorities: string[];
  };
  summary: TecSummary;
};

async function json<T>(pending: Response | Promise<Response>): Promise<T> {
  const response = await pending;
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}
export const startTec = () =>
  json<TecExecution>(fetch("/api/cuadre-tec/executions", { method: "POST" }));
export const getTec = (id: string) =>
  json<TecExecution>(fetch(`/api/cuadre-tec/executions/${id}`));
export function getTecRows(
  params: Record<string, string | number>,
  signal?: AbortSignal,
) {
  const query = new URLSearchParams(
    Object.entries(params).map(([key, value]) => [key, String(value)]),
  );
  return json<TecRows>(fetch(`/api/cuadre-tec/rows?${query}`, { signal }));
}
export const saveTecComments = (
  changes: { recordId: number; comment: string; expectedVersion: number }[],
) =>
  json<{ updated: number; errors: string[] }>(
    fetch("/api/cuadre-tec/comments", {
      method: "PATCH",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ changes }),
    }),
  );
export const openTec = async (target: "file" | "folder") => {
  const response = await fetch(`/api/cuadre-tec/open-${target}`, {
    method: "POST",
  });
  if (!response.ok)
    throw new Error(
      (await response.json().catch(() => ({}))).message ?? "No se pudo abrir",
    );
};
export const openTecUrls = (recordIds: number[]) =>
  json<{ opened: number; errors: string[] }>(
    fetch("/api/cuadre-tec/open-urls", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ recordIds }),
    }),
  );
export type WorkspaceExport = {
  id: string;
  basename: string;
  downloadUrl: string;
};
export const exportTecWorkspace = () =>
  json<WorkspaceExport>(
    fetch("/api/cuadre-tec/workspace/export", { method: "POST" }),
  );
export const importTecWorkspace = (file: File) => {
  const body = new FormData();
  body.append("file", file);
  return json<{ records: number; backup: string; message: string }>(
    fetch("/api/cuadre-tec/workspace/import", { method: "POST", body }),
  );
};
export const openTecWorkspaceFolder = () =>
  json<{ status: string }>(
    fetch("/api/cuadre-tec/workspace/open-folder", { method: "POST" }),
  );
