export type ConnectionState =
  | "STOPPED"
  | "STARTING"
  | "AUTHENTICATING"
  | "CONNECTED"
  | "DEGRADED"
  | "ERROR";

export type ServiceName =
  | "AWS_SSO"
  | "AURORA"
  | "OPENSEARCH"
  | "IMPORTER"
  | "DATAGRAVITY"
  | "AFTERSALES_SESSION";

export interface ServiceStatus {
  service: ServiceName;
  state: ConnectionState;
  message: string;
  endpoint: string;
  lastCheckedAt: string | null;
  lastConnectedAt: string | null;
}

export interface SystemStatus {
  overallState: string;
  operationInProgress: boolean;
  generatedAt: string;
  services: ServiceStatus[];
}

async function parseResponse(response: Response): Promise<SystemStatus> {
  if (!response.ok) {
    throw new Error(`No se pudo consultar el estado (${response.status})`);
  }
  return response.json() as Promise<SystemStatus>;
}

export async function getSystemStatus(): Promise<SystemStatus> {
  try {
    return parseResponse(await fetch("/api/system/status"));
  } catch (reason) {
    if (reason instanceof TypeError) {
      throw new Error(
        "El servidor local no está disponible. Inicia la aplicación con run.bat.",
      );
    }
    throw reason;
  }
}

export async function controlConnections(
  action: "stop" | "restart",
): Promise<void> {
  const response = await fetch(`/api/system/connections/${action}`, {
    method: "POST",
  });
  if (!response.ok) {
    const error = await response
      .json()
      .catch(() => ({ message: "Operacion rechazada" }));
    throw new Error(error.message ?? "Operacion rechazada");
  }
}
