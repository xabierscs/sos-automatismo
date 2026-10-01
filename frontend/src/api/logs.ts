export interface OperationalLogEntry {
  sequence: number;
  timestamp: string;
  level: "INFO" | "WARN" | "ERROR";
  message: string;
  identifiers: Record<string, string[]>;
}

export interface OperationalLogFile {
  id: string;
  task: string;
  date: string;
  session: string;
  fileName: string;
  operation: string;
  scopes: string[];
  logs: OperationalLogEntry[];
}

export async function getOperationalLogs(): Promise<OperationalLogFile[]> {
  const response = await fetch("/api/logs");
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}
