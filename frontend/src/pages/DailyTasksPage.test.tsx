import { fireEvent, render, screen } from "@testing-library/react";
import { describe, expect, it } from "vitest";
import { DailyTasksPage } from "./DailyTasksPage";

describe("DailyTasksPage", () => {
  it("shows the four templates and asks for confirmation", () => {
    render(<DailyTasksPage />);

    expect(screen.getByText("Informe Denuncias")).toBeInTheDocument();
    expect(screen.getByText("Cuadre Venta - Postventa")).toBeInTheDocument();
    expect(
      screen.getByText("Reindexado grids descuadradas"),
    ).toBeInTheDocument();
    expect(
      screen.getByText("Revisión de productos (AMANDA)"),
    ).toBeInTheDocument();

    fireEvent.click(
      screen.getByRole("button", { name: "CREAR TAREAS DIARIAS" }),
    );

    expect(screen.getByRole("alertdialog")).toHaveTextContent(
      "¿Crear las cuatro tareas diarias?",
    );
  });
});
