import { Redirect, useLocalSearchParams } from 'expo-router';
import { View } from 'react-native';

import { QRCode, qrSvgString } from '@/components/QRCode';
import { Sheet } from '@/components/Sheet';
import { AppText, PrimaryButton } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { isEmbeddedPreview } from '@/lib/env';
import { printHTML } from '@/lib/print';

const escape = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c] ?? c);

export default function StickerSheet() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t } = useI18n();
  const labels = useLabels();
  const asset = useStore((s) => s.assets.find((a) => a.id === id));
  if (!asset) return <Redirect href="/assets" />;
  // Opens this asset in the app (deep link scheme from app.json).
  const link = `homemanager://assets/${asset.id}`;
  const print = () =>
    printHTML(`<!doctype html><html><head><meta charset="utf-8"><title>${escape(asset.name)}</title>
<style>body{font-family:system-ui,sans-serif;margin:24px}.s{display:inline-flex;flex-direction:column;align-items:center;gap:6px;border:1px dashed #999;border-radius:12px;padding:14px;margin:6px;width:220px}
.n{font-weight:700;font-size:15px;text-align:center}.p{color:#555;font-size:12px}</style></head><body>
${[0, 1, 2, 3].map(() => `<div class="s">${qrSvgString(link, 160)}<div class="n">${escape(asset.name)}</div><div class="p">${escape(labels.property(asset.propertyId))}</div></div>`).join('')}
</body></html>`);
  return (
    <Sheet title={t('qrSticker')} footer={isEmbeddedPreview() ? undefined : <PrimaryButton label={t('printLabel')} icon="printer" onPress={print} />}>
      <AppText variant="sub" color="muted">
        {t('qrStickerBody')}
      </AppText>
      <View style={{ alignItems: 'center', gap: 10, paddingVertical: 12 }}>
        <View style={{ padding: 12, borderRadius: 16, backgroundColor: '#FFFFFF' }}>
          <QRCode value={link} size={200} />
        </View>
        <AppText variant="bodyStrong">{asset.name}</AppText>
        <AppText variant="sub" color="muted">
          {labels.property(asset.propertyId)}
        </AppText>
      </View>
    </Sheet>
  );
}
