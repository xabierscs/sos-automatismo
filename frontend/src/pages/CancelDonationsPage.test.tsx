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
    expect(
      screen.getByRole("button", { name: "CANCELAR SELECCIONADAS" }),
    ).toBeDisabled();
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
});
