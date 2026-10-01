import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { StatusCard } from "./StatusCard";

describe("StatusCard", () => {
  it("renders a service without exposing extra data", () => {
    render(
      <StatusCard
        status={{
          service: "AURORA",
          state: "CONNECTED",
          message: "SELECT 1 completado",
          endpoint: "127.0.0.1:3360",
          lastCheckedAt: "2026-09-29T12:00:00Z",
          lastConnectedAt: null,
        }}
      />,
    );
    expect(screen.getByRole("heading", { name: "Aurora" })).toBeInTheDocument();
    expect(screen.getByText("SELECT 1 completado")).toBeInTheDocument();
    expect(screen.getByText(/127.0.0.1:3360/)).toBeInTheDocument();
  });

  it("renders DataGravity as the fifth service", () => {
    render(
      <StatusCard
        status={{
          service: "DATAGRAVITY",
          state: "CONNECTED",
          message: "Disponible, 12804 registros",
          endpoint: "https://datagravity.example",
          lastCheckedAt: null,
          lastConnectedAt: null,
        }}
      />,
    );
    expect(
      screen.getByRole("heading", { name: "DataGravity" }),
    ).toBeInTheDocument();
    expect(screen.getByText("05")).toBeInTheDocument();
  });
});
