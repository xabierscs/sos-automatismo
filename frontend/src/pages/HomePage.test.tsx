import { render, screen } from "@testing-library/react";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { getSystemStatus } from "../api/system";
import { HomePage } from "./HomePage";

vi.mock("../api/system", () => ({ getSystemStatus: vi.fn() }));

const connectedStatus = {
  overallState: "READY",
  operationInProgress: false,
  generatedAt: "2026-10-02T10:00:00Z",
  services: [
    "AWS_SSO",
    "AURORA",
    "OPENSEARCH",
    "IMPORTER",
    "DATAGRAVITY",
    "AFTERSALES_SESSION",
  ].map((service) => ({
    service,
    state: "CONNECTED",
    message: "Disponible",
    endpoint: "",
    lastCheckedAt: "2026-10-02T10:00:00Z",
    lastConnectedAt: "2026-10-02T10:00:00Z",
  })),
};

describe("HomePage", () => {
  beforeEach(() => {
    vi.mocked(getSystemStatus).mockResolvedValue(connectedStatus as never);
  });

  it("shows only the available system and operational entries", () => {
    render(<HomePage />);
    const links = screen.getAllByRole("link");
    expect(links.some((link) => link.getAttribute("href") === "/status")).toBe(
      true,
    );
    expect(
      links.some((link) => link.getAttribute("href") === "/revivir-pedido"),
    ).toBe(true);
    expect(
      links.some(
        (link) =>
          link.getAttribute("href") ===
          "/tareas-operativas/crear-tareas-diarias",
      ),
    ).toBe(true);
    expect(
      links.some(
        (link) =>
          link.getAttribute("href") ===
          "/tareas-operativas/cancelar-donaciones",
      ),
    ).toBe(true);
    expect(
      links.some(
        (link) => link.getAttribute("href") === "/cuadres/resell-informes",
      ),
    ).toBe(true);
    expect(
      links.some((link) => link.getAttribute("href") === "/system/logs"),
    ).toBe(true);
    expect(
      links.some((link) => link.getAttribute("href") === "/stores-merchants"),
    ).toBe(true);
    expect(screen.queryByText("Migración progresiva")).not.toBeInTheDocument();
  });

  it("shows that everything is available only when every service is connected", async () => {
    render(<HomePage />);

    const statusLink = await screen.findByRole("link", {
      name: "Todo disponible. Ver estado del sistema",
    });
    expect(statusLink).toHaveAttribute("href", "/status");
    expect(statusLink).toHaveClass("is-available");
  });

  it("shows a warning when any service is not connected", async () => {
    vi.mocked(getSystemStatus).mockResolvedValue({
      ...connectedStatus,
      services: connectedStatus.services.map((service, index) =>
        index === 0 ? { ...service, state: "ERROR" } : service,
      ),
    } as never);

    render(<HomePage />);

    expect(
      await screen.findByRole("link", {
        name: "Revisar conexiones. Ver estado del sistema",
      }),
    ).toHaveClass("is-warning");
  });
});
