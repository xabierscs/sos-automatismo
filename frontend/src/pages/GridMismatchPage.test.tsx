import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { GridMismatchPage } from "./GridMismatchPage";

const session = {
  id: "session-1",
  status: "IDLE",
  operation: null,
  markets: [],
  createdAt: "2026-09-30T10:00:00Z",
  startedAt: null,
  finishedAt: null,
  logDirectory: "logs/descuadre-grids/10-00-00",
  logs: [
    {
      sequence: 1,
      timestamp: "2026-09-30T10:00:00Z",
      level: "INFO",
      message: "Sesion iniciada",
      identifiers: {},
    },
  ],
};

describe("GridMismatchPage", () => {
  afterEach(() => vi.restoreAllMocks());

  it("creates a session and starts clean for selected markets", async () => {
    const fetchMock = vi
      .spyOn(globalThis, "fetch")
      .mockImplementation((input) => {
        const url = String(input);
        const body = url.endsWith("active-not-indexed")
          ? 3
          : url.endsWith("inactive-indexed")
            ? 2
            : url.endsWith("groups-without-active-products")
              ? 1
              : session;
        return Promise.resolve(
          new Response(JSON.stringify(body), {
            status: url.includes("/counts/") ? 200 : 201,
            headers: { "Content-Type": "application/json" },
          }),
        );
      });
    render(<GridMismatchPage />);

    expect(await screen.findByText("Sesion iniciada")).toBeInTheDocument();
    expect(
      await screen.findByRole("button", { name: "REFRESCAR CONTEOS" }),
    ).toBeInTheDocument();
    expect(await screen.findByText("3")).toBeInTheDocument();
    expect(await screen.findByText("2")).toBeInTheDocument();
    expect(await screen.findByText("1")).toBeInTheDocument();
    fireEvent.click(screen.getByText("ZARA UK"));
    fireEvent.click(screen.getByText("ZARA US"));
    fireEvent.click(screen.getByRole("button", { name: /LANZAR CLEAN/ }));
    fireEvent.click(screen.getByRole("button", { name: "Lanzar clean" }));

    await waitFor(() =>
      expect(fetchMock).toHaveBeenCalledWith(
        "/api/descuadre-grids/sessions/session-1/operations",
        expect.anything(),
      ),
    );
    expect(fetchMock).toHaveBeenCalledWith(
      "/api/descuadre-grids/sessions/session-1/operations",
      expect.objectContaining({
        method: "POST",
        body: JSON.stringify({ operation: "CLEAN", markets: ["GB", "US"] }),
      }),
    );
  });
});
