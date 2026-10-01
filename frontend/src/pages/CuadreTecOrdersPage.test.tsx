import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { CuadreTecOrdersPage } from "./CuadreTecOrdersPage";

const rows = {
  items: [
    {
      recordId: 1,
      commentVersion: 0,
      active: true,
      firstSeenAt: "2026-01-01T00:00:00Z",
      lastSeenAt: "2026-01-01T00:00:00Z",
      disappearedAt: null,
      orderId: "1101",
      comentario: "",
      orderStatus: "DELIVERED",
      caso: "OK",
      priority: 99,
      mismatched: false,
      tracking: "TR",
      storeName: "ZARA",
      placedAt: "2026",
      windowEnd: "",
      groupOrderId: "G1",
      trackingNumber: "TN",
      inDropOff: "",
      collected: "",
      inDropPoint: "",
      delivered: "2026",
      cancelType: "",
      url: "https://example.test/order",
    },
    {
      recordId: 2,
      commentVersion: 3,
      active: true,
      firstSeenAt: "2026-01-01T00:00:00Z",
      lastSeenAt: "2026-01-01T00:00:00Z",
      disappearedAt: null,
      orderId: "1101",
      comentario: "otro",
      orderStatus: "DELIVERED",
      caso: "ERROR",
      priority: 1,
      mismatched: true,
      tracking: "TR2",
      storeName: "ZARA",
      placedAt: "2026",
      windowEnd: "",
      groupOrderId: "G2",
      trackingNumber: "TN2",
      inDropOff: "",
      collected: "",
      inDropPoint: "",
      delivered: "2026",
      cancelType: "",
      url: "https://example.test/order2",
    },
  ],
  total: 2,
  filteredTotal: 2,
  page: 0,
  size: 100,
  options: {
    stores: ["ZARA"],
    statuses: ["DELIVERED"],
    cases: ["OK"],
    priorities: ["99"],
  },
  summary: { total: 1, ok: 1, mismatched: 0, cases: { OK: 1 } },
};

describe("CuadreTecOrdersPage", () => {
  afterEach(() => vi.restoreAllMocks());
  it("loads, filters, edits, saves and opens selected URLs", async () => {
    vi.spyOn(globalThis, "fetch").mockImplementation(async (input, init) => {
      const url = String(input);
      if (url.includes("/comments"))
        return new Response(JSON.stringify({ updated: 1, errors: [] }), {
          status: 200,
        });
      if (url.includes("/open-urls"))
        return new Response(JSON.stringify({ opened: 1, errors: [] }), {
          status: 200,
        });
      if (url.includes("/executions") && init?.method === "POST")
        return new Response(
          JSON.stringify({
            id: "e1",
            status: "COMPLETED",
            stage: "COMPLETED",
            message: "ok",
            rows: 1,
            percent: 100,
            result: rows.summary,
          }),
          { status: 202 },
        );
      return new Response(JSON.stringify(rows), { status: 200 });
    });
    render(<CuadreTecOrdersPage />);
    expect(await screen.findAllByText("1101")).toHaveLength(2);
    expect(screen.getByLabelText("Página actual")).toHaveValue(1);
    expect(screen.getByText("/ 1")).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText("Página actual"), {
      target: { value: "" },
    });
    expect(screen.getByLabelText("Página actual")).toHaveValue(null);
    fireEvent.change(screen.getByLabelText("Página actual"), {
      target: { value: "1" },
    });
    fireEvent.keyDown(screen.getByLabelText("Página actual"), { key: "Enter" });
    expect(screen.getAllByText("1101")[0].closest("tr")).toHaveClass("case-ok");
    fireEvent.change(screen.getByLabelText("Buscar"), {
      target: { value: "1101" },
    });
    fireEvent.change(screen.getByLabelText("Comentario 1101 (1)"), {
      target: { value: "revisado" },
    });
    fireEvent.click(screen.getByRole("button", { name: "Guardar 1 cambios" }));
    await waitFor(() =>
      expect(fetch).toHaveBeenCalledWith(
        "/api/cuadre-tec/comments",
        expect.objectContaining({ method: "PATCH" }),
      ),
    );
    fireEvent.click(screen.getByLabelText("Seleccionar 1101 (1)"));
    fireEvent.click(screen.getByRole("button", { name: "Abrir URLs" }));
    fireEvent.click(
      screen
        .getByRole("alertdialog")
        .querySelector(".confirm-dialog-actions button:last-child")!,
    );
    await waitFor(() =>
      expect(fetch).toHaveBeenCalledWith(
        "/api/cuadre-tec/open-urls",
        expect.objectContaining({ method: "POST" }),
      ),
    );
    const commentRequest = vi
      .mocked(fetch)
      .mock.calls.find(([url]) => String(url).includes("/comments"));
    expect(JSON.parse(String(commentRequest?.[1]?.body))).toEqual({
      changes: [{ recordId: 1, comment: "revisado", expectedVersion: 0 }],
    });
    expect(screen.queryByText(/YA NO PRESENTES/)).not.toBeInTheDocument();
  });
});
