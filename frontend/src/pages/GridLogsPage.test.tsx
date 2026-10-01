import { fireEvent, render, screen } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { GridLogsPage } from "./GridLogsPage";

describe("GridLogsPage", () => {
  afterEach(() => vi.restoreAllMocks());

  it("shows stored sessions and their structured events", async () => {
    vi.spyOn(globalThis, "fetch").mockResolvedValue(
      new Response(
        JSON.stringify([
          {
            id: "descuadre-grids/20260930/10-00/10-00-15-clean.jsonl",
            task: "descuadre-grids",
            date: "20260930",
            session: "10-00",
            fileName: "10-00-15-clean.jsonl",
            operation: "CLEAN",
            scopes: ["GB", "US"],
            logs: [
              {
                sequence: 1,
                timestamp: "2026-09-30T10:00:00Z",
                level: "INFO",
                message: "clean-product-index OK",
                identifiers: { EXTERNAL_STORE_ID: ["10706"] },
              },
            ],
          },
        ]),
        { status: 200, headers: { "Content-Type": "application/json" } },
      ),
    );

    render(<GridLogsPage />);
    expect(await screen.findByText("10-00-15-clean.jsonl")).toBeInTheDocument();
    expect(screen.getByText("clean-product-index OK")).toBeInTheDocument();
    expect(
      screen.getByText(
        (_, element) =>
          element?.tagName === "SMALL" &&
          element.textContent?.includes("GB / US") === true,
      ),
    ).toBeInTheDocument();
    expect(screen.getByLabelText("BUSCAR EN LOS LOGS")).toBeInTheDocument();
    expect(screen.getByText("EXTERNAL_STORE_ID")).toBeInTheDocument();
    expect(screen.getByText("001")).toBeInTheDocument();
    expect(screen.getByText("1 eventos")).toBeInTheDocument();

    fireEvent.click(screen.getByRole("button", { name: "ERROR" }));
    expect(
      screen.getByText("No hay eventos con estos filtros."),
    ).toBeInTheDocument();
  });
});
