import type { ServiceName, ServiceStatus } from "../api/system";

const labels: Record<ServiceName, string> = {
  AWS_SSO: "AWS SSO",
  AURORA: "Aurora",
  OPENSEARCH: "OpenSearch",
  IMPORTER: "Importer",
  DATAGRAVITY: "DataGravity",
  AFTERSALES_SESSION: "Aftersales",
};

export function StatusCard({ status }: { status: ServiceStatus }) {
  return (
    <article className={`status-card state-${status.state.toLowerCase()}`}>
      <span className="card-index">
        {String(Object.keys(labels).indexOf(status.service) + 1).padStart(
          2,
          "0",
        )}
      </span>
      <header>
        <h2>{labels[status.service]}</h2>
        <span className="state">
          <i aria-hidden="true" />
          {status.state}
        </span>
      </header>
      <div className="card-detail">
        <p>{status.message}</p>
        {status.endpoint && <small>{status.endpoint}</small>}
      </div>
      <time dateTime={status.lastCheckedAt ?? undefined}>
        {status.lastCheckedAt
          ? new Date(status.lastCheckedAt).toLocaleTimeString([], {
              hour: "2-digit",
              minute: "2-digit",
              second: "2-digit",
            })
          : "--:--:--"}
      </time>
    </article>
  );
}
