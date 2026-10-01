import { StrictMode } from "react";
import type { ReactNode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App";
import { HomePage } from "./pages/HomePage";
import { ReviveOrderPage } from "./pages/ReviveOrderPage";
import { ResellReportsPage } from "./pages/ResellReportsPage";
import { GridMismatchPage } from "./pages/GridMismatchPage";
import { GridLogsPage } from "./pages/GridLogsPage";
import { PostSalesReconciliationPage } from "./pages/PostSalesReconciliationPage";
import { DailyTasksPage } from "./pages/DailyTasksPage";
import { CuadreTecOrdersPage } from "./pages/CuadreTecOrdersPage";
import { StoresMerchantsPage } from "./pages/StoresMerchantsPage";
import { CancelDonationsPage } from "./pages/CancelDonationsPage";
import "./styles.css";

const pages: Record<string, ReactNode> = {
  "/home": <HomePage />,
  "/status": <App />,
  "/revivir-pedido": <ReviveOrderPage />,
  "/tareas-operativas/crear-tareas-diarias": <DailyTasksPage />,
  "/tareas-operativas/cancelar-donaciones": <CancelDonationsPage />,
  "/descuadre-grids": <GridMismatchPage />,
  "/system/logs": <GridLogsPage />,
  "/cuadres/resell-informes": <ResellReportsPage />,
  "/cuadres/cuadre-postventa": <PostSalesReconciliationPage />,
  "/cuadres/cuadre-tec-pedidos": <CuadreTecOrdersPage />,
  "/stores-merchants": <StoresMerchantsPage />,
};
const page = pages[window.location.pathname] ?? <HomePage />;

createRoot(document.getElementById("root")!).render(
  <StrictMode>{page}</StrictMode>,
);
