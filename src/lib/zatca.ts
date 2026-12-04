// Saudi e-invoices (ZATCA) carry a QR code: base64 of TLV fields.
// Tag 1 seller name, 2 VAT number, 3 timestamp, 4 invoice total (with VAT), 5 VAT total.
// Phase 2 invoices add more tags (hash, signature, key) which we ignore.

import type { ReceiptQR } from '@/data/types';

const B64 = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';

export function base64ToBytes(input: string): Uint8Array | null {
  const clean = input.trim().replace(/\s+/g, '').replace(/-/g, '+').replace(/_/g, '/').replace(/=+$/, '');
  if (!clean || /[^A-Za-z0-9+/]/.test(clean)) return null;
  const out: number[] = [];
  let buffer = 0;
  let bits = 0;
  for (const ch of clean) {
    buffer = (buffer << 6) | B64.indexOf(ch);
    bits += 6;
    if (bits >= 8) {
      bits -= 8;
      out.push((buffer >> bits) & 0xff);
    }
  }
  return Uint8Array.from(out);
}

export function utf8Decode(bytes: Uint8Array): string {
  let out = '';
  let i = 0;
  while (i < bytes.length) {
    const b = bytes[i++];
    if (b < 0x80) out += String.fromCharCode(b);
    else if (b >= 0xc0 && b < 0xe0) out += String.fromCharCode(((b & 0x1f) << 6) | (bytes[i++] & 0x3f));
    else if (b >= 0xe0 && b < 0xf0) out += String.fromCharCode(((b & 0x0f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f));
    else {
      const cp = ((b & 0x07) << 18) | ((bytes[i++] & 0x3f) << 12) | ((bytes[i++] & 0x3f) << 6) | (bytes[i++] & 0x3f);
      out += String.fromCodePoint(cp);
    }
  }
  return out;
}

export function utf8Encode(text: string): number[] {
  const out: number[] = [];
  for (const ch of text) {
    const cp = ch.codePointAt(0) ?? 0;
    if (cp < 0x80) out.push(cp);
    else if (cp < 0x800) out.push(0xc0 | (cp >> 6), 0x80 | (cp & 0x3f));
    else if (cp < 0x10000) out.push(0xe0 | (cp >> 12), 0x80 | ((cp >> 6) & 0x3f), 0x80 | (cp & 0x3f));
    else out.push(0xf0 | (cp >> 18), 0x80 | ((cp >> 12) & 0x3f), 0x80 | ((cp >> 6) & 0x3f), 0x80 | (cp & 0x3f));
  }
  return out;
}

export function bytesToBase64(bytes: number[] | Uint8Array): string {
  let out = '';
  for (let i = 0; i < bytes.length; i += 3) {
    const [a, b = 0, c = 0] = [bytes[i], bytes[i + 1], bytes[i + 2]];
    const n = (a << 16) | (b << 8) | c;
    out += B64[(n >> 18) & 63] + B64[(n >> 12) & 63];
    out += i + 1 < bytes.length ? B64[(n >> 6) & 63] : '=';
    out += i + 2 < bytes.length ? B64[n & 63] : '=';
  }
  return out;
}

/** Decode a ZATCA QR payload. Returns null if it isn't one. */
export function decodeZatcaQR(payload: string): ReceiptQR | null {
  const bytes = base64ToBytes(payload);
  if (!bytes || bytes.length < 6) return null;
  const fields: Record<number, string> = {};
  let i = 0;
  while (i + 2 <= bytes.length) {
    const tag = bytes[i];
    let len = bytes[i + 1];
    let start = i + 2;
    // Lengths over 127 use the long form (0x81 nn / 0x82 nn nn) in some generators.
    if (len === 0x81) {
      len = bytes[i + 2];
      start = i + 3;
    } else if (len === 0x82) {
      len = (bytes[i + 2] << 8) | bytes[i + 3];
      start = i + 4;
    }
    if (start + len > bytes.length) break;
    if (tag >= 1 && tag <= 5) fields[tag] = utf8Decode(bytes.slice(start, start + len));
    i = start + len;
  }
  const total = Number(fields[4]);
  const vat = Number(fields[5]);
  if (!fields[1] || !Number.isFinite(total)) return null;
  return {
    seller: fields[1].trim(),
    vatNumber: (fields[2] ?? '').trim(),
    timestamp: (fields[3] ?? '').trim(),
    total,
    vat: Number.isFinite(vat) ? vat : 0,
  };
}

/** Build a ZATCA QR payload (used for tests and the sample receipt). */
export function encodeZatcaQR(q: ReceiptQR): string {
  const parts = [q.seller, q.vatNumber, q.timestamp, q.total.toFixed(2), q.vat.toFixed(2)];
  const bytes: number[] = [];
  parts.forEach((value, index) => {
    const enc = utf8Encode(value);
    bytes.push(index + 1, enc.length, ...enc);
  });
  return bytesToBase64(bytes);
}

/** The receipt date ('YYYY-MM-DD') from the QR timestamp, if it has one. */
export function qrDate(q: ReceiptQR): string | null {
  const m = /^(\d{4}-\d{2}-\d{2})/.exec(q.timestamp);
  return m ? m[1] : null;
}
