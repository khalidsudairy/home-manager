import { useRef } from 'react';
import { View } from 'react-native';

import { SecondaryButton } from './ui';

export function FilePicker({ label, onPick }: { label: string; onPick: (fileName: string) => void }) {
  const input = useRef<HTMLInputElement | null>(null);
  return (
    <View>
      <input
        ref={input}
        type="file"
        accept="image/*,application/pdf"
        style={{ display: 'none' }}
        onChange={(e) => {
          const file = e.currentTarget.files?.[0];
          if (file) onPick(file.name);
        }}
      />
      <SecondaryButton label={label} icon="upload" onPress={() => input.current?.click()} />
    </View>
  );
}
