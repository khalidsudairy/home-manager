// Phones (Expo build): photos from the library through expo-image-picker. PDFs are added from the
// native iOS and Android apps, which have full document pickers.
import * as ImagePicker from 'expo-image-picker';

export type PickedFile = { name: string; mime: string; dataUrl: string; size: number };

export async function pickFiles(opts: { imagesOnly?: boolean; multiple?: boolean; camera?: boolean } = {}): Promise<PickedFile[]> {
  try {
    const options: ImagePicker.ImagePickerOptions = { mediaTypes: ['images'], allowsMultipleSelection: !!opts.multiple, quality: 0.7, base64: true };
    const result = opts.camera ? await ImagePicker.launchCameraAsync(options) : await ImagePicker.launchImageLibraryAsync(options);
    if (result.canceled) return [];
    return result.assets
      .filter((a) => a.base64)
      .map((a, i) => ({
        name: a.fileName ?? `photo-${Date.now()}-${i}.jpg`,
        mime: 'image/jpeg',
        dataUrl: `data:image/jpeg;base64,${a.base64}`,
        size: Math.round(((a.base64 ?? '').length * 3) / 4),
      }));
  } catch {
    return [];
  }
}
