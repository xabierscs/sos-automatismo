import { useEffect, useState } from "react";
import { getSystemStatus, type SystemStatus } from "../api/system";

const STATUS_POLL_INTERVAL_MS = 4000;

type Tool = {
  code: string;
  title: string;
  description: string;
  href: string;
  meta: string;
};

type Category = {
  code: string;
  id: string;
  name: string;
  description: string;
  tools: Tool[];
};

const categories: Category[] = [
  {
    code: "01",
    id: "system-status",
    name: "SYSTEM",
    description: "Infraestructura y conexiones del entorno local.",
    tools: [
      {
        code: "SYS-01",
        title: "System Status",
        description:
          "AWS SSO, Aurora, OpenSearch, Importer, DataGravity y sesión Aftersales.",
        href: "/status",
        meta: "6 SERVICIOS",
      },
      {
        code: "SYS-02",
        title: "Logs",
        description: "Histórico de sesiones y operaciones de todas las tareas.",
        href: "/system/logs",
        meta: "LOGS PERSISTENTES",
      },
      {
        code: "SYS-03",
        title: "Stores / Merchants",
        description: "Referencia de merchants y Store IDs por país en PRO.",
        href: "/stores-merchants",
        meta: "03 MERCHANTS / 17 STORES",
      },
    ],
  },
  {
    code: "02",
    id: "operational-tasks",
    name: "TAREAS OPERATIVAS",
    description: "Acciones guiadas para soporte y postventa.",
    tools: [
      {
        code: "OPS-01",
        title: "Crear Tareas Diarias",
        description: "Alta de solicitudes operativas diarias en Jira.",
        href: "/tareas-operativas/crear-tareas-diarias",
        meta: "JIRA / ITSMECOM",
      },
      {
        code: "OPS-02",
        title: "Revivir Pedido",
        description: "Consulta y análisis previo de pedidos Aftersales.",
        href: "/revivir-pedido",
        meta: "AFTERSALES",
      },
      {
        code: "OPS-03",
        title: "Descuadre Grids",
        description: "Cuadre de datos y limpieza de índices por mercado.",
        href: "/descuadre-grids",
        meta: "GB / EK / US",
      },
      {
        code: "OPS-04",
        title: "Cancelar Donaciones",
        description:
          "Cancelación secuencial y verificación completa del crédito.",
        href: "/tareas-operativas/cancelar-donaciones",
        meta: "DONATE / CRÉDITOS",
      },
    ],
  },
  {
    code: "03",
    id: "reconciliations",
    name: "CUADRES",
    description: "Extracciones y controles de consistencia operativa.",
    tools: [
      {
        code: "REC-01",
        title: "Resell Informes",
        description: "Generación XLSX de productos y pedidos desde Aurora.",
        href: "/cuadres/resell-informes",
        meta: "PRODUCTOS / PEDIDOS",
      },
      {
        code: "REC-02",
        title: "Cuadre Postventa",
        description:
          "Conciliación de pedidos y estados entre Venta y Postventa.",
        href: "/cuadres/cuadre-postventa",
        meta: "AURORA / MONGODB",
      },
      {
        code: "REC-03",
        title: "Cuadre TEC Pedidos",
        description:
          "Clasificación, comentarios y exportación de pedidos TEC desde DataGravity.",
        href: "/cuadres/cuadre-tec-pedidos",
        meta: "DATAGRAVITY / XLSX",
      },
    ],
  },
];

function ToolCard({ tool, number }: { tool: Tool; number: string }) {
  return (
    <a className="catalog-card" href={tool.href}>
      <div className="catalog-card-top">
        <span>{number}</span>
        <span>{tool.code}</span>
      </div>
      <div className="catalog-card-body">
        <h3>{tool.title}</h3>
        <p>{tool.description}</p>
      </div>
      <div className="catalog-card-bottom">
        <span>{tool.meta}</span>
        <b aria-hidden="true">↗</b>
      </div>
    </a>
  );
}

export function HomePage() {
  const [systemStatus, setSystemStatus] = useState<SystemStatus | null>(null);
  const [statusUnavailable, setStatusUnavailable] = useState(false);
  const toolCount = categories.reduce(
    (total, category) => total + category.tools.length,
    0,
  );
  const allConnected =
    systemStatus !== null &&
    systemStatus.services.length > 0 &&
    systemStatus.services.every((service) => service.state === "CONNECTED");
  const statusLabel = allConnected
    ? "Todo disponible"
    : systemStatus === null && !statusUnavailable
      ? "Comprobando sistema"
      : "Revisar conexiones";

  useEffect(() => {
    let active = true;

    async function refreshStatus() {
      try {
        const nextStatus = await getSystemStatus();
        if (active) {
          setSystemStatus(nextStatus);
          setStatusUnavailable(false);
        }
      } catch {
        if (active) {
          setSystemStatus(null);
          setStatusUnavailable(true);
        }
      }
    }

    void refreshStatus();
    const timer = window.setInterval(
      () => void refreshStatus(),
      STATUS_POLL_INTERVAL_MS,
    );
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, []);

  return (
    <main className="portal-page">
      <nav className="portal-nav" aria-label="Navegación principal">
        <a className="brand" href="/home">
          SOS / AUTOMATISMO
        </a>
        <div className="nav-meta">
          <span>PREOWNED SUPPORT</span>
          <span>LOCAL WORKSPACE</span>
        </div>
      </nav>

      <header className="portal-header">
        <div className="portal-title">
          <span className="eyebrow">Operations directory</span>
          <h1>
            Soporte
            <br />
            operativo
          </h1>
        </div>
        <div className="portal-overview">
          <p>
            Herramientas locales para supervisar, consultar y conciliar la
            operación de PreOwned.
          </p>
          <a
            className={`home-system-status ${allConnected ? "is-available" : "is-warning"}`}
            href="/status"
            aria-label={`${statusLabel}. Ver estado del sistema`}
          >
            <span className="home-system-status-dot" aria-hidden="true" />
            <span>
              <small>ESTADO DEL SISTEMA</small>
              <strong>{statusLabel}</strong>
            </span>
            <b aria-hidden="true">↗</b>
          </a>
          <dl>
            <div>
              <dt>CATEGORÍAS</dt>
              <dd>{String(categories.length).padStart(2, "0")}</dd>
            </div>
            <div>
              <dt>HERRAMIENTAS</dt>
              <dd>{String(toolCount).padStart(2, "0")}</dd>
            </div>
          </dl>
        </div>
      </header>

      <div className="portal-layout">
        <aside className="category-index" aria-label="Categorías">
          <span className="index-label">ÍNDICE</span>
          <ol>
            {categories.map((category) => (
              <li key={category.id}>
                <a href={`#${category.id}`}>
                  <span>{category.code}</span>
                  {category.name}
                </a>
              </li>
            ))}
          </ol>
          <small>
            Las herramientas se ejecutan localmente sobre conexiones seguras.
          </small>
        </aside>

        <div className="category-catalog">
          {categories.map((category) => (
            <section
              className="catalog-section"
              id={category.id}
              key={category.id}
            >
              <header className="catalog-heading">
                <span>{category.code}</span>
                <div>
                  <h2>{category.name}</h2>
                  <p>{category.description}</p>
                </div>
                <small>
                  {String(category.tools.length).padStart(2, "0")} OBJETO
                </small>
              </header>
              <div className="catalog-grid">
                {category.tools.map((tool, index) => (
                  <ToolCard
                    key={tool.code}
                    tool={tool}
                    number={`${category.code}.${index + 1}`}
                  />
                ))}
              </div>
            </section>
          ))}
        </div>
      </div>

      <footer className="portal-footer">
        <span>SOS AUTOMATISMO</span>
        <span>INDITEX / PREOWNED</span>
        <span>2026</span>
      </footer>
    </main>
  );
}
