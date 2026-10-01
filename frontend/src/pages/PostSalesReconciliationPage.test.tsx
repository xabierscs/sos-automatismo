import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { PostSalesReconciliationPage } from "./PostSalesReconciliationPage";

const completed = {
  id: "execution-1",
  status: "COMPLETED",
  stage: "COMPLETED",
  message: "Cuadre generado",
  rows: 3,
  percent: 100,
  createdAt: "2026-09-30T10:00:00Z",
  startedAt: "2026-09-30T10:00:01Z",
  finishedAt: "2026-09-30T10:00:02Z",
  result: {
    id: "file-1",
    name: "cuadre.xlsx",
    rows: 3,
    totalSql: 2,
    totalMongo: 2,
    matched: 1,
    onlySql: 1,
    onlyMongo: 1,
    review: 0,
    matchPercentage: 50,
  },
};

describe("PostSalesReconciliationPage", () => {
  afterEach(() => vi.restoreAllMocks());

  it("shows progress result actions without a download link", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(JSON.stringify(completed), {
        status: 202,
        headers: { "Content-Type": "application/json" },
      }),
    );
    render(<PostSalesReconciliationPage />);
    fireEvent.click(screen.getByRole("button", { name: "EJECUTAR CUADRE" }));
    fireEvent.click(screen.getByRole("button", { name: "Ejecutar cuadre" }));
    expect(
      await screen.findByRole("dialog", { name: "Cuadre completado" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Abrir archivo" }),
    ).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "Ir a la carpeta" }),
    ).toBeInTheDocument();
    expect(
      screen.queryByRole("link", { name: /descargar/i }),
    ).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole("button", { name: "Abrir archivo" }));
    await waitFor(() =>
      expect(fetch).toHaveBeenLastCalledWith(
        "/api/cuadre-postventa/executions/execution-1/open-file",
        { method: "POST" },
      ),
    );
  });
});
