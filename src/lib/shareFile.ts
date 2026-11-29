import { Share } from 'react-native';

/** Phones: hand the text to the share sheet (Mail, Files, WhatsApp…). */
export async function shareTextFile(fileName: string, _mime: string, content: string): Promise<boolean> {
  try {
    await Share.share({ title: fileName, message: content });
    return true;
  } catch {
    return false;
  }
}
