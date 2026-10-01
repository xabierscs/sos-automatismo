import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ResellReportsPage } from "./ResellReportsPage";

describe("ResellReportsPage", () => {
  afterEach(() => vi.restoreAllMocks());

  it("offers all report modes and starts a product execution", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify({
          id: "execution-1",
          type: "PRODUCTOS",
          status: "PENDING",
          stage: "PENDING",
          message: "Ejecución en cola",
          rows: 0,
          percent: 0,
          createdAt: "2026-09-30T10:00:00Z",
          startedAt: null,
          finishedAt: null,
          files: [],
        }),
        { status: 202, headers: { "Content-Type": "application/json" } },
      ),
    );
    render(<ResellReportsPage />);
    expect(
      screen.getByRole("heading", { name: "Productos" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("heading", { name: "Pedidos" }),
    ).toBeInTheDocument();
    expect(screen.getByRole("heading", { name: "Ambos" })).toBeInTheDocument();
    fireEvent.click(screen.getAllByRole("button", { name: "GENERAR" })[0]);
    expect(fetch).not.toHaveBeenCalled();
    expect(
      screen.getByRole("alertdialog", {
        name: "¿Generar informe de productos?",
      }),
    ).toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Generar informe" }));
    await waitFor(() =>
      expect(fetch).toHaveBeenCalledWith(
        "/api/resell-informes/executions",
        expect.objectContaining({ method: "POST" }),
      ),
    );
    expect(await screen.findByText("GENERANDO")).toBeInTheDocument();
  });
});
