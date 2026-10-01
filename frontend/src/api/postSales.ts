export type ExecutionStatus = "PENDING" | "RUNNING" | "COMPLETED" | "FAILED";

export interface PostSalesResult {
  id: string;
  name: string;
  rows: number;
  totalSql: number;
  totalMongo: number;
  matched: number;
  onlySql: number;
  onlyMongo: number;
  review: number;
  matchPercentage: number;
}

export interface PostSalesExecution {
  id: string;
  status: ExecutionStatus;
  stage: string;
  message: string;
  rows: number;
  percent: number | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  result: PostSalesResult | null;
}

async function readExecution(response: Response): Promise<PostSalesExecution> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}

export async function startPostSales(): Promise<PostSalesExecution> {
  return readExecution(
    await fetch("/api/cuadre-postventa/executions", { method: "POST" }),
  );
}

export async function getPostSales(id: string): Promise<PostSalesExecution> {
  return readExecution(await fetch(`/api/cuadre-postventa/executions/${id}`));
}

export async function openPostSalesResult(
  id: string,
  target: "file" | "folder",
): Promise<void> {
  const response = await fetch(
    `/api/cuadre-postventa/executions/${id}/open-${target}`,
    { method: "POST" },
  );
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "No se pudo abrir el resultado" }));
    throw new Error(body.message ?? "No se pudo abrir el resultado");
  }
}

export async function openPostSalesFolder(): Promise<void> {
  const response = await fetch("/api/cuadre-postventa/executions/open-folder", {
    method: "POST",
  });
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "No se pudo abrir la carpeta de resultados" }));
    throw new Error(
      body.message ?? "No se pudo abrir la carpeta de resultados",
    );
  }
}
