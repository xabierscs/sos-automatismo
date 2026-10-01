export type DailyTaskStatus = "PENDING" | "RUNNING" | "COMPLETED" | "FAILED";

export interface DailyTaskExecution {
  id: string;
  status: DailyTaskStatus;
  stage: string;
  message: string;
  completedTasks: number;
  totalTasks: number;
  percent: number;
  issueKeys: string[];
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
}

async function readExecution(response: Response): Promise<DailyTaskExecution> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}

export async function startDailyTasks(): Promise<DailyTaskExecution> {
  return readExecution(
    await fetch("/api/tareas-diarias/executions", { method: "POST" }),
  );
}

export async function getDailyTasks(id: string): Promise<DailyTaskExecution> {
  return readExecution(await fetch(`/api/tareas-diarias/executions/${id}`));
}
