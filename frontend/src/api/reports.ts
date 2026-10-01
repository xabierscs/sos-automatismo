export type ReportType = "PRODUCTOS" | "PEDIDOS" | "AMBOS";
export type ExecutionStatus = "PENDING" | "RUNNING" | "COMPLETED" | "FAILED";

export interface ReportFile {
  id: string;
  type: ReportType;
  name: string;
  rows: number;
  size: number;
  downloadUrl: string;
}

export interface ReportExecution {
  id: string;
  type: ReportType;
  status: ExecutionStatus;
  stage: string;
  message: string;
  rows: number;
  percent: number | null;
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  files: ReportFile[];
}

async function readResponse(response: Response): Promise<ReportExecution> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}

export async function startReport(type: ReportType): Promise<ReportExecution> {
  return readResponse(
    await fetch("/api/resell-informes/executions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ type }),
    }),
  );
}

export async function getReport(id: string): Promise<ReportExecution> {
  return readResponse(await fetch(`/api/resell-informes/executions/${id}`));
}
