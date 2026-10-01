import {
  cleanup,
  fireEvent,
  render,
  screen,
  waitFor,
} from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ReviveOrderPage } from "./ReviveOrderPage";

const analysis = {
  count: 2,
  sessionRenewed: false,
  orders: [
    {
      orderId: "110000000000360",
      status: "OK",
      error: null,
      groupId: "group-1",
      market: "ZARA EK",
      storeId: 10701,
      externalStatus: "CANCELLED",
      fechaCreacion: "01/09/2026 10:00",
      fechaCancelacion: "08/09/2026 10:00",
      cancelacionReason: "TIMEOUT",
      enviarCorreo: true,
      totalExpedicion: "10.00 EUR",
      totalExpedicionRaw: { value: 1000, currency: "EUR", exponent: 2 },
      tracking: null,
    },
    {
      orderId: "110000000000361",
      status: "OK",
      error: null,
      groupId: "group-2",
      market: "ZARA UK",
      storeId: 10706,
      externalStatus: "CANCELLED",
      fechaCreacion: null,
      fechaCancelacion: null,
      cancelacionReason: null,
      enviarCorreo: false,
      totalExpedicion: null,
      totalExpedicionRaw: null,
      tracking: null,
    },
  ],
};

describe("ReviveOrderPage", () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it("starts the selected orders with their store in analysis order", async () => {
    const execution = {
      id: "execution-1",
      status: "PENDING",
      stage: "PENDING",
      message: "Ejecucion en cola",
      total: 2,
      processed: 0,
      percent: 0,
      createdAt: "2026-09-30T10:00:00Z",
      startedAt: null,
      finishedAt: null,
      results: [],
    };
    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      .mockImplementation((input) => {
        const url = String(input);
        const body = url.endsWith("/analyze") ? analysis : execution;
        return Promise.resolve(
          new Response(JSON.stringify(body), {
            status: url.endsWith("/analyze") ? 200 : 202,
            headers: { "Content-Type": "application/json" },
          }),
        );
      });
    render(<ReviveOrderPage />);

    fireEvent.change(screen.getByLabelText("LISTA DE PEDIDOS"), {
      target: { value: "110000000000360\n110000000000361" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONFIRMAR CONSULTA" }));
    fireEvent.click(screen.getByRole("button", { name: "Consultar pedidos" }));
    await screen.findByText("group-1");
    fireEvent.click(screen.getByRole("button", { name: "SELECCIONAR TODOS" }));
    fireEvent.click(screen.getByRole("button", { name: "REVIVIR" }));
    fireEvent.click(screen.getByRole("button", { name: "Revivir pedidos" }));

    await waitFor(() =>
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/aftersales/orders/revive-executions",
        expect.objectContaining({
          method: "POST",
          body: JSON.stringify({
            orders: [
              { orderId: "110000000000360", storeId: 10701 },
              { orderId: "110000000000361", storeId: 10706 },
            ],
          }),
        }),
      ),
    );
    expect(screen.getByText("REVIVIENDO")).toBeInTheDocument();
    expect(screen.getByText("0 / 2 pedidos finalizados")).toBeInTheDocument();
  });

  it("creates a repayment link from raw amount and copies it from the order", async () => {
    const completed = {
      id: "repayment-1",
      status: "COMPLETED",
      stage: "COMPLETED",
      message: "Todos los links de repago se han creado",
      total: 1,
      processed: 1,
      percent: 100,
      createdAt: "2026-09-30T10:00:00Z",
      startedAt: "2026-09-30T10:00:00Z",
      finishedAt: "2026-09-30T10:00:01Z",
      results: [
        {
          orderId: "110000000000360",
          storeId: 10701,
          success: true,
          repaymentLink: "https://buy.stripe.com/test-link",
          error: null,
        },
      ],
    };
    const writeText = vi.fn().mockResolvedValue(undefined);
    Object.defineProperty(navigator, "clipboard", {
      value: { writeText },
      configurable: true,
    });
    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      .mockImplementation((input) => {
        const url = String(input);
        const body = url.endsWith("/analyze") ? analysis : completed;
        return Promise.resolve(
          new Response(JSON.stringify(body), {
            status: url.endsWith("/analyze") ? 200 : 202,
            headers: { "Content-Type": "application/json" },
          }),
        );
      });
    render(<ReviveOrderPage />);

    fireEvent.change(screen.getByLabelText("LISTA DE PEDIDOS"), {
      target: { value: "110000000000360" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONFIRMAR CONSULTA" }));
    fireEvent.click(screen.getByRole("button", { name: "Consultar pedidos" }));
    await screen.findByText("group-1");
    fireEvent.click(
      screen.getByLabelText("Seleccionar pedido 110000000000360"),
    );
    fireEvent.click(screen.getByRole("button", { name: "CREAR LINK REPAGO" }));
    fireEvent.click(screen.getByRole("button", { name: "Crear links" }));

    await waitFor(() =>
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/aftersales/orders/repayment-link-executions",
        expect.objectContaining({
          method: "POST",
          body: JSON.stringify({
            orders: [
              {
                order: "110000000000360",
                store: 10701,
                price_data: { value: 1000, currency: "EUR", exponent: 2 },
              },
            ],
          }),
        }),
      ),
    );
    expect(
      await screen.findByText(/https:\/\/buy\.stripe\.com\/test-link/),
    ).toBeInTheDocument();
    fireEvent.click(
      screen.getByLabelText("Copiar link de repago del pedido 110000000000360"),
    );
    await waitFor(() =>
      expect(writeText).toHaveBeenCalledWith(
        "https://buy.stripe.com/test-link",
      ),
    );
  });
});
