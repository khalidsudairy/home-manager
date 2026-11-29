// Phones: a text field that expects YYYY-MM-DD (or YYYY-MM). A native picker can replace this later.
import { TextField } from './ui';

type Props = {
  label: string;
  hint?: string;
  value: string;
  onChange: (v: string) => void;
  error?: string;
  mode?: 'date' | 'month';
  nativeID?: string;
};

export function DateField({ label, hint, value, onChange, error, mode = 'date', nativeID }: Props) {
  return (
    <TextField
      nativeID={nativeID}
      label={label}
      hint={hint}
      value={value}
      onChangeText={onChange}
      placeholder={mode === 'month' ? 'YYYY-MM' : 'YYYY-MM-DD'}
      keyboardType="numbers-and-punctuation"
      autoCapitalize="none"
      error={error}
    />
  );
}
