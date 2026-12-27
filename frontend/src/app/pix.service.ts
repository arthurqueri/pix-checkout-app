import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';

export interface Charge {
  id: string;
  txid: string;
  pixKey: string;
  receiverName: string;
  receiverCity: string;
  description: string | null;
  amountCents: number;
  payload: string;
  status: 'PENDING' | 'PAID';
  endToEndId: string | null;
  createdAt: string;
  paidAt: string | null;
}

export interface CreateCharge {
  pixKey: string;
  receiverName: string;
  receiverCity: string;
  description?: string;
  amountCents: number;
}

@Injectable({ providedIn: 'root' })
export class PixService {
  private readonly http = inject(HttpClient);
  private readonly api = 'http://localhost:8080/api';

  createCharge(data: CreateCharge): Observable<Charge> {
    return this.http.post<Charge>(`${this.api}/charges`, data);
  }

  listCharges(): Observable<Charge[]> {
    return this.http.get<Charge[]>(`${this.api}/charges`);
  }

  /** Simula o webhook do PSP confirmando o pagamento. */
  simulatePayment(charge: Charge): Observable<Charge> {
    return this.http.post<Charge>(`${this.api}/webhooks/pix`, {
      txid: charge.txid,
      endToEndId: 'E' + Date.now().toString().padStart(31, '0'),
    });
  }
}
