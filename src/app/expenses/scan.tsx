// Read a Saudi e-invoice QR from a receipt photo (web) or pasted text, then open the expense form filled in.
import { useRouter } from 'expo-router';
import { useRef, useState } from 'react';
import { Platform, View } from 'react-native';

import { KeyValue } from '@/components/more-ui';
import { readQRFromFile } from '@/components/qrImage';
import { Sheet } from '@/components/Sheet';
import { AppText, Note, PrimaryButton, SecondaryButton, TextField, TextLink } from '@/components/ui';
import type { ReceiptQR } from '@/data/types';
import { useI18n } from '@/i18n';
import { decodeZatcaQR, encodeZatcaQR } from '@/lib/zatca';

export default function ScanReceipt() {
  const { t, money } = useI18n();
  const router = useRouter();
  const [text, setText] = useState('');
  const [payload, setPayload] = useState<string>();
  const [result, setResult] = useState<ReceiptQR | null>(null);
  const [error, setError] = useState<string>();
  const input = useRef<HTMLInputElement | null>(null);

  const accept = (raw: string | null) => {
    if (!raw) {
      setResult(null);
      setError(t('qrNotFound'));
      return;
    }
    const q = decodeZatcaQR(raw);
    if (!q) {
      setResult(null);
      setError(t('qrInvalid'));
      return;
    }
    setError(undefined);
    setPayload(raw);
    setResult(q);
  };

  const sample = () => {
    const now = new Date();
    const q: ReceiptQR = { seller: 'Panda Retail Co.', vatNumber: '300000000000003', timestamp: now.toISOString().slice(0, 19) + 'Z', total: 128.75, vat: 16.79 };
    accept(encodeZatcaQR(q));
  };

  return (
    <Sheet
      title={t('receiptTitle')}
      footer={
        result && payload ? (
          <PrimaryButton label={t('useThis')} icon="check" onPress={() => router.replace(`/expenses/new?qr=${encodeURIComponent(payload)}`)} />
        ) : (
          <SecondaryButton label={t('enterByHand')} onPress={() => router.replace('/expenses/new')} />
        )
      }
    >
      <AppText variant="sub" color="muted">
        {t('receiptBody')}
      </AppText>
      {Platform.OS === 'web' ? (
        <View>
          <input
            ref={input}
            type="file"
            accept="image/*"
            capture="environment"
            style={{ display: 'none' }}
            onChange={async (e) => {
              const file = e.currentTarget.files?.[0];
              if (file) accept(await readQRFromFile(file));
            }}
          />
          <PrimaryButton label={t('chooseReceipt')} icon="camera" onPress={() => input.current?.click()} />
        </View>
      ) : null}
      <TextField nativeID="qr-text" label={t('pasteQR')} value={text} onChangeText={setText} autoCapitalize="none" multiline />
      <SecondaryButton label={t('readQR')} icon="qr" onPress={() => accept(text.trim() || null)} />
      <View style={{ alignItems: 'center' }}>
        <TextLink label={t('tryExample')} onPress={sample} />
      </View>
      {error ? <Note tone="warning">{error}</Note> : null}
      {result ? (
        <View>
          <KeyValue label={t('seller')} value={result.seller} />
          <KeyValue label={t('vatNumber')} value={result.vatNumber} />
          <KeyValue label={t('date')} value={result.timestamp.replace('T', ' ').replace('Z', '')} />
          <KeyValue label={t('vat')} value={money(result.vat)} />
          <KeyValue label={t('total')} value={money(result.total)} strong />
        </View>
      ) : null}
      <Note>{t('photoReadNote')}</Note>
    </Sheet>
  );
}
