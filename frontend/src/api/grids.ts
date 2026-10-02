export type GridMarket = "GB" | "EK" | "US";
export type GridOperation = "CUADRE" | "CLEAN";
export type GridSessionStatus = "IDLE" | "RUNNING" | "COMPLETED" | "FAILED";

export interface GridLogEntry {
  sequence: number;
  timestamp: string;
  level: "INFO" | "WARN" | "ERROR";
  message: string;
  identifiers: Record<string, string[]>;
}

export interface GridTaskSession {
  id: string;
  status: GridSessionStatus;
  operation: GridOperation | null;
  markets: GridMarket[];
  createdAt: string;
  startedAt: string | null;
  finishedAt: string | null;
  logDirectory: string | null;
  logs: GridLogEntry[];
}

export interface GridCounts {
  activeNotIndexed: number;
  inactiveIndexed: number;
  groupsWithoutActiveProducts: number;
}

async function readResponse(response: Response): Promise<GridTaskSession> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}

export async function createGridSession(): Promise<GridTaskSession> {
  return readResponse(
    await fetch("/api/descuadre-grids/sessions", { method: "POST" }),
  );
}

export async function getGridSession(id: string): Promise<GridTaskSession> {
  return readResponse(await fetch(`/api/descuadre-grids/sessions/${id}`));
}

export async function startGridOperation(
  id: string,
  operation: GridOperation,
  markets: GridMarket[] = [],
): Promise<GridTaskSession> {
  return readResponse(
    await fetch(`/api/descuadre-grids/sessions/${id}/operations`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ operation, markets }),
    }),
  );
}

export type GridCountKey = keyof GridCounts;

const COUNT_PATHS: Record<GridCountKey, string> = {
  activeNotIndexed: "active-not-indexed",
  inactiveIndexed: "inactive-indexed",
  groupsWithoutActiveProducts: "groups-without-active-products",
};

export async function getGridCount(key: GridCountKey): Promise<number> {
  const response = await fetch(
    `/api/descuadre-grids/sessions/counts/${COUNT_PATHS[key]}`,
  );
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}
