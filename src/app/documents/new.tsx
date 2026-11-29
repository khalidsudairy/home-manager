// Add a document to an asset, property or project (staff papers have their own sheet under staff/[id]).
import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { FilePicker } from '@/components/FilePicker';
import { Sheet } from '@/components/Sheet';
import { DOCUMENT_ICON } from '@/components/status';
import { ChoiceChips, FieldLabel, Note, PrimaryButton, TextField } from '@/components/ui';
import { useStore } from '@/data/store';
import { ASSET_DOCUMENT_TYPES, type DocumentOwner, type DocumentType } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate } from '@/lib/dates';

export default function NewDocument() {
  const params = useLocalSearchParams<{ ownerType?: string; ownerId?: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const addDocument = useStore((s) => s.addDocument);
  const [type, setType] = useState<DocumentType>('receipt');
  const [name, setName] = useState('');
  const [expiry, setExpiry] = useState('');
  const [fileName, setFileName] = useState<string>();
  const [error, setError] = useState<string>();
  const ownerType = (params.ownerType ?? 'asset') as DocumentOwner;
  const save = () => {
    if (expiry && !isValidISODate(expiry)) return setError(t('invalidDate'));
    addDocument({ ownerType, ownerId: params.ownerId ?? '', name: name.trim() || t(`doc_${type}`), type, expiry: expiry || undefined, fileName });
    router.back();
  };
  return (
    <Sheet title={t('addDocument')} footer={<PrimaryButton label={t('saveDocument')} onPress={save} />}>
      <View>
        <FieldLabel label={t('documentType')} />
        <ChoiceChips options={ASSET_DOCUMENT_TYPES.map((d) => ({ value: d, label: t(`doc_${d}`), icon: DOCUMENT_ICON[d] }))} value={type} onChange={setType} />
      </View>
      <TextField nativeID="adoc-name" label={t('documentName')} hint={t('optional')} value={name} onChangeText={setName} placeholder={t(`doc_${type}`)} />
      <DateField nativeID="adoc-expiry" label={t('expiry')} hint={t('optional')} value={expiry} onChange={setExpiry} error={error} />
      <View>
        <FieldLabel label={t('file')} />
        <FilePicker label={fileName ? t('fileChosen', { name: fileName }) : t('chooseFile')} onPick={setFileName} />
      </View>
      <Note>{t('fileNote')}</Note>
    </Sheet>
  );
}
