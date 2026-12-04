// Report a problem with an asset (staff and Admins). Admins turn reports into repair jobs in Maintenance.
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { assetIcon } from '@/components/assetIcons';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { StoredImage } from '@/components/StoredImage';
import { ChoiceChips, FieldError, FieldLabel, Note, PrimaryButton, Row, SecondaryButton, TextField } from '@/components/ui';
import { propertyLabel, useMyName, useRole } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { pickFiles, type PickedFile } from '@/lib/pickFiles';
import { saveFile } from '@/sync/files';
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
  const [photo, setPhoto] = useState<PickedFile>();
  const [photoError, setPhotoError] = useState<string>();
  const pick = async (camera: boolean) => {
    const [f] = await pickFiles({ imagesOnly: true, camera });
    if (f) {
      setPhoto(f);
      setPhotoError(undefined);
    }
  };
  const choices = assets.filter((a) => a.propertyId === propertyId && a.status !== 'wishlist' && a.status !== 'sold' && a.status !== 'disposed');

  const send = async () => {
    if (!text.trim()) return setError(t('required'));
    setSaving(true);
    const id = newId('rep');
    let stored;
    if (photo) {
      // Staff may only upload under receipts/<their user id> (storage rules in the migration).
      const userId = useStore.getState().session.userId ?? 'me';
      const res = await saveFile(photo, `receipts/${userId}`, `report-${id}.jpg`);
      if (!res.ok) {
        setSaving(false);
        return setPhotoError(res.error === 'tooLarge' ? t('fileTooLarge') : t('uploadFailed', { message: res.message ?? '' }));
      }
      stored = res.file;
    }
    const fixed = await autocorrect(text.trim());
    put('reports', {
      id,
      photo: stored,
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
      <View>
        <FieldLabel label={t('photo')} hint={t('optional')} />
        {photo ? <StoredImage file={{ dataUrl: photo.dataUrl }} style={{ width: '100%', height: 180, borderRadius: 14, marginBottom: 10 }} /> : null}
        <Row gap={10}>
          <SecondaryButton label={photo ? t('changePhoto') : t('addPhotos')} icon="upload" onPress={() => pick(false)} style={{ flex: 1 }} />
          {photo ? (
            <SecondaryButton label={t('removePhoto')} icon="trash" onPress={() => setPhoto(undefined)} style={{ flex: 1 }} />
          ) : (
            <SecondaryButton label={t('takePhoto')} icon="camera" onPress={() => pick(true)} style={{ flex: 1 }} />
          )}
        </Row>
        <FieldError message={photoError} />
      </View>
      <Note>{t('autocorrectNote')}</Note>
    </Sheet>
  );
}
