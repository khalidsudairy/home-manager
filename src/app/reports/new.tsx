// Report a problem with an asset (staff and Admins). Admins turn reports into repair jobs in Maintenance.
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { assetIcon } from '@/components/assetIcons';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { propertyLabel, useMyName, useRole } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { autocorrect } from '@/sync/autocorrect';

export default function NewReport() {
  const params = useLocalSearchParams<{ assetId?: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const { isStaff, me } = useRole();
  const myName = useMyName();
  const assets = useStore((s) => s.assets);
  const allProperties = useStore((s) => s.properties);
  const put = useStore((s) => s.put);
  const preset = assets.find((a) => a.id === params.assetId);
  const properties = isStaff && me ? allProperties.filter((p) => me.propertyIds.includes(p.id)) : allProperties;
  const [propertyId, setPropertyId] = useState(preset?.propertyId ?? properties[0]?.id ?? '');
  const [assetId, setAssetId] = useState(preset?.id ?? '');
  const [text, setText] = useState('');
  const [error, setError] = useState<string>();
  const [saving, setSaving] = useState(false);
  const choices = assets.filter((a) => a.propertyId === propertyId && a.status !== 'wishlist' && a.status !== 'sold' && a.status !== 'disposed');

  const send = async () => {
    if (!text.trim()) return setError(t('required'));
    setSaving(true);
    const fixed = await autocorrect(text.trim());
    put('reports', {
      id: newId('rep'),
      propertyId,
      assetId: assetId || undefined,
      description: fixed.text,
      descriptionOriginal: fixed.original,
      reportedByName: myName,
      reportedByStaffId: isStaff ? me?.id : undefined,
      date: todayISO(),
      status: 'new',
    }, fixed.text);
    setSaving(false);
    router.back();
  };

  return (
    <Sheet title={t('reportProblem')} footer={<PrimaryButton label={t('sendReport')} icon="check" onPress={send} disabled={saving} />}>
      {properties.length > 1 ? (
        <View>
          <FieldLabel label={t('property')} />
          <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={(v) => { setPropertyId(v); setAssetId(''); }} />
        </View>
      ) : null}
      {choices.length > 0 ? (
        <View>
          <FieldLabel label={t('whichItem')} hint={t('optional')} />
          <ChoiceChips options={choices.map((a) => ({ value: a.id, label: a.name, icon: assetIcon(a) }))} value={assetId} onChange={(v) => setAssetId(v === assetId ? '' : v)} />
        </View>
      ) : null}
      <TextField nativeID="report-text" label={t('problemDescription')} value={text} onChangeText={setText} multiline error={error} />
      <Note>{t('autocorrectNote')}</Note>
    </Sheet>
  );
}
