// Phones: camera scanning and file picking arrive with the native build (document scanner + file storage).
import { SecondaryButton } from './ui';

export function FilePicker({ label }: { label: string; onPick: (fileName: string) => void }) {
  return <SecondaryButton label={label} icon="upload" onPress={() => undefined} />;
}
