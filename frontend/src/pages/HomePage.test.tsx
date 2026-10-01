import { render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { HomePage } from "./HomePage";

describe("HomePage", () => {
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
});
