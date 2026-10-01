import { cleanup, render, screen, within } from "@testing-library/react";
import { afterEach, describe, expect, it } from "vitest";
import { StoresMerchantsPage } from "./StoresMerchantsPage";

afterEach(cleanup);

describe("StoresMerchantsPage", () => {
  it("shows the operational PRO merchants", () => {
    render(<StoresMerchantsPage />);

    expect(screen.getByText("ZARA UK")).toBeInTheDocument();
    expect(screen.getByText("ZARA EK")).toBeInTheDocument();
    expect(screen.getByText("ZARA US")).toBeInTheDocument();
    expect(screen.getByText(/antiguos merchants FR y EL/)).toBeInTheDocument();
  });

  it("shows every country store", () => {
    render(<StoresMerchantsPage />);
    const table = screen.getByRole("table", { name: "Store IDs por país" });
    const rows = within(table).getAllByRole("row");

    expect(rows).toHaveLength(18);
    expect(within(table).getByText("10703")).toBeInTheDocument();
    expect(within(table).getByText("Francia")).toBeInTheDocument();
    expect(within(table).getAllByText("M700 / EK")).toHaveLength(15);
  });
});
