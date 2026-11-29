import * as Print from 'expo-print';

/** Phones: the system print sheet, which can also save a PDF. */
export async function printHTML(html: string): Promise<boolean> {
  try {
    await Print.printAsync({ html });
    return true;
  } catch {
    return false;
  }
}
