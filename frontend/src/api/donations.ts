export interface DonationOrder {
  orderId: string;
  storeId: string;
  status: string;
  creditId: string | null;
  createdDate: string;
  updatedDate: string;
  marketIso: string;
  donationType: string;
  customerName: string;
  amountValue: number | null;
  currency: string;
  exponent: number | null;
}

export interface DonationResult {
  orderId: string;
  storeId: string;
  success: boolean;
  creditId: string | null;
  creditStatus: string | null;
  error: string | null;
}

export interface DonationExecution {
  id: string;
  status: "PENDING" | "RUNNING" | "COMPLETED" | "FAILED" | "CANCELLED";
  stage: string;
  message: string;
  currentOrderId: string | null;
  currentCreditId: string | null;
  currentCreditStatus: string | null;
  total: number;
  processed: number;
  percent: number;
  results: DonationResult[];
}

async function read<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const body = await response
      .json()
      .catch(() => ({ message: "Error de comunicación" }));
    throw new Error(body.message ?? "Error de comunicación");
  }
  return response.json();
}

const body = (orderIds: string[]) => ({
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ orderIds }),
});

export async function inspectDonations(orderIds: string[]) {
  return read<DonationOrder[]>(
    await fetch("/api/donations/cancellations/inspect", body(orderIds)),
  );
}

export async function startDonationCancellation(orderIds: string[]) {
  return read<DonationExecution>(
    await fetch("/api/donations/cancellations/executions", body(orderIds)),
  );
}

export async function getDonationCancellation(id: string) {
  return read<DonationExecution>(
    await fetch(`/api/donations/cancellations/executions/${id}`),
  );
}

export async function stopDonationCancellation(id: string) {
  return read<DonationExecution>(
    await fetch(`/api/donations/cancellations/executions/${id}/cancel`, {
      method: "POST",
    }),
  );
}
