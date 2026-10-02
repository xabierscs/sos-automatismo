import {
  act,
  cleanup,
  fireEvent,
  render,
  screen,
} from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { CancelDonationsPage } from "./CancelDonationsPage";

describe("CancelDonationsPage", () => {
  afterEach(() => {
    cleanup();
    vi.restoreAllMocks();
  });

  it("loads donations without selecting them automatically", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValue({
      ok: true,
      json: async () => [
        {
          orderId: "111200000007364",
          storeId: "10701",
          status: "CANCELED",
          creditId: "credit-1",
          createdDate: "",
          updatedDate: "",
          marketIso: "ES",
          donationType: "ONLINE",
          customerName: "Marta",
          amountValue: 195,
          currency: "EUR",
          exponent: 2,
        },
      ],
    } as Response);
    render(<CancelDonationsPage />);
    fireEvent.change(screen.getByLabelText("IDs de pedidos"), {
      target: { value: "[111200000007364]" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONSULTAR PEDIDOS" }));
    expect(await screen.findByText("credit-1")).toBeInTheDocument();
    expect(screen.getAllByText("111200000007364")).not.toHaveLength(0);
    expect(screen.getByRole("checkbox")).not.toBeChecked();
    expect(screen.getByRole("checkbox")).toBeDisabled();
    expect(screen.getByText("DEVOLUCIÓN DETECTADA")).toBeInTheDocument();
    expect(
      screen.getByRole("button", { name: "CANCELAR SELECCIONADAS" }),
    ).toBeDisabled();
  });

  it("selects donations from the whole card and supports selecting all", async () => {
    const donations = ["111200000007364", "111200000007715"];
    vi.spyOn(globalThis, "fetch").mockImplementation((input, init) => {
      const orderId = JSON.parse(String(init?.body)).orderIds[0];
      return Promise.resolve(
        new Response(
          JSON.stringify([
            {
              orderId,
              storeId: "10701",
              status: "CANCELED",
              creditId: null,
              createdDate: "",
              updatedDate: "",
              marketIso: "ES",
              donationType: "ONLINE",
            },
          ]),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      );
    });
    render(<CancelDonationsPage />);
    fireEvent.change(screen.getByLabelText("IDs de pedidos"), {
      target: { value: donations.join(" ") },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONSULTAR PEDIDOS" }));

    const firstCheckbox = await screen.findByLabelText(
      `Seleccionar donación ${donations[0]}`,
    );
    fireEvent.click(firstCheckbox.closest("article")!);
    expect(firstCheckbox).toBeChecked();

    fireEvent.click(screen.getByRole("button", { name: "SELECCIONAR TODOS" }));
    expect(
      screen.getByLabelText(`Seleccionar donación ${donations[0]}`),
    ).toBeChecked();
    expect(
      screen.getByLabelText(`Seleccionar donación ${donations[1]}`),
    ).toBeChecked();
    expect(
      screen.getByRole("button", { name: "DESELECCIONAR TODOS" }),
    ).toBeInTheDocument();
  });

  it("shows non-blocking progress while inspecting orders sequentially", async () => {
    let resolveFirst: ((response: Response) => void) | undefined;
    vi.spyOn(globalThis, "fetch").mockImplementationOnce(
      () =>
        new Promise<Response>((resolve) => {
          resolveFirst = resolve;
        }),
    );
    render(<CancelDonationsPage />);
    fireEvent.change(screen.getByLabelText("IDs de pedidos"), {
      target: { value: "111200000007364 111200000007715" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONSULTAR PEDIDOS" }));

    expect(
      await screen.findByText("CONSULTANDO DONACIONES"),
    ).toBeInTheDocument();
    expect(screen.getByText("PEDIDO 1 DE 2")).toBeInTheDocument();
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();

    await act(async () => {
      resolveFirst?.({
        ok: false,
        json: async () => ({ message: "Consulta detenida" }),
      } as Response);
    });
    expect(await screen.findByRole("alert")).toHaveTextContent(
      "Consulta detenida",
    );
  });

  it("shows completed history and prevents cancelling the order again", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify([
          {
            orderId: "111200000007911",
            storeId: "10701",
            status: "CANCELED",
            creditId: "credit-completed",
            createdDate: "",
            updatedDate: "",
            marketIso: "ES",
            donationType: "ONLINE",
            cancellation: {
              orderId: "111200000007911",
              operationStatus: "COMPLETED",
              creditId: "credit-completed",
              creditStatus: "COMPLETED",
              message: "Credito verificado correctamente",
              updatedAt: "2026-10-02T10:00:00Z",
              reviewRequired: false,
            },
          },
        ]),
        { status: 200, headers: { "Content-Type": "application/json" } },
      ),
    );
    render(<CancelDonationsPage />);
    fireEvent.change(screen.getByLabelText("IDs de pedidos"), {
      target: { value: "111200000007911" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONSULTAR PEDIDOS" }));

    expect(await screen.findByText("YA DEVUELTO")).toBeInTheDocument();
    expect(
      screen.getByText("Credito verificado correctamente"),
    ).toBeInTheDocument();
    expect(screen.getByRole("checkbox")).toBeDisabled();
  });

  it("reviews a pending credit before updating its stored status", async () => {
    const fetchMock = vi.spyOn(globalThis, "fetch");
    fetchMock
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify([
            {
              orderId: "111200000007912",
              storeId: "10701",
              status: "CANCELED",
              creditId: "credit-pending",
              createdDate: "",
              updatedDate: "",
              marketIso: "ES",
              donationType: "ONLINE",
              cancellation: {
                orderId: "111200000007912",
                operationStatus: "REVIEW_REQUIRED",
                creditId: "credit-pending",
                creditStatus: null,
                message: "Revisa el creditId y actualiza su estado.",
                updatedAt: "2026-10-02T10:00:00Z",
                reviewRequired: true,
              },
            },
          ]),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            orderId: "111200000007912",
            creditId: "credit-pending",
            creditStatus: "COMPLETED",
            checkedAt: "2026-10-02T10:01:00Z",
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            orderId: "111200000007912",
            operationStatus: "COMPLETED",
            creditId: "credit-pending",
            creditStatus: "COMPLETED",
            message: "Credito verificado correctamente",
            updatedAt: "2026-10-02T10:02:00Z",
            reviewRequired: false,
          }),
          { status: 200, headers: { "Content-Type": "application/json" } },
        ),
      );
    render(<CancelDonationsPage />);
    fireEvent.change(screen.getByLabelText("IDs de pedidos"), {
      target: { value: "111200000007912" },
    });
    fireEvent.click(screen.getByRole("button", { name: "CONSULTAR PEDIDOS" }));

    fireEvent.click(
      await screen.findByRole("button", { name: "REVISAR CREDIT" }),
    );
    expect(
      await screen.findByText("Resultado revisado: COMPLETED"),
    ).toBeInTheDocument();
    const update = screen.getByRole("button", { name: "UPDATE CREDIT" });
    expect(update).toBeEnabled();
    fireEvent.click(update);
    expect(await screen.findByText("YA DEVUELTO")).toBeInTheDocument();
  });
});
