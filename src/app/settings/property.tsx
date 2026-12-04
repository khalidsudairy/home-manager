import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { useStore } from '@/data/store';
import type { PropertyKind } from '@/data/types';
import { useI18n } from '@/i18n';

const KINDS: PropertyKind[] = ['home', 'farm', 'apartment', 'restHouse', 'other'];

export default function AddPropertyScreen() {
  const { t } = useI18n();
  const router = useRouter();
  const addProperty = useStore((s) => s.addProperty);
  const [kind, setKind] = useState<PropertyKind>('restHouse');
  const [name, setName] = useState('');
  const save = () => {
    // An empty name shows the type in the current language ("Farm" / "المزرعة").
    addProperty(name.trim(), kind);
    router.back();
  };

  return (
    <Sheet title={t('addProperty')} footer={<PrimaryButton label={t('saveProperty')} onPress={save} />}>
      <View>
        <FieldLabel label={t('propertyKind')} />
        <ChoiceChips options={KINDS.map((k) => ({ value: k, label: t(`kind_${k}`), icon: KIND_ICON[k] }))} value={kind} onChange={setKind} />
      </View>
      <TextField nativeID="prop-name" label={t('propertyName')} value={name} onChangeText={setName} placeholder={t(`kind_${kind}`)} hint={t('optional')} />
    </Sheet>
  );
}
