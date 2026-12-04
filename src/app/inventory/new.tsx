import { useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DeleteButton } from '@/components/more-ui';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { parseAmount } from '@/components/status';
import { ChoiceChips, FieldLabel, PrimaryButton, TextField } from '@/components/ui';
import { propertyLabel, useMyName } from '@/data/hooks';
import { setStockQuantity } from '@/data/inventory';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';

/** Add a stock item, or edit one with ?id=. */
export default function StockItemForm() {
  const params = useLocalSearchParams<{ id?: string }>();
  const { t } = useI18n();
  const router = useRouter();
  const myName = useMyName();
  const existing = useStore((s) => s.inventory.find((i) => i.id === params.id));
  const properties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const remove = useStore((s) => s.remove);
  const [name, setName] = useState(existing?.name ?? '');
  const [unit, setUnit] = useState(existing?.unit ?? '');
  const [quantity, setQuantity] = useState(existing ? String(existing.quantity) : '');
  const [lowAt, setLowAt] = useState(existing ? String(existing.lowAt) : '1');
  const [propertyId, setPropertyId] = useState(existing?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? ''));
  const [error, setError] = useState<string>();
  const save = () => {
    if (!name.trim()) return setError(t('required'));
    const q = Math.max(0, Math.round(parseAmount(quantity) || 0));
    const l = Math.max(0, Math.round(parseAmount(lowAt) || 0));
    setStockQuantity({ ...(existing ?? {}), id: existing?.id ?? newId('inv'), propertyId, name: name.trim(), unit: unit.trim() || undefined, quantity: q, lowAt: l }, q, myName);
    router.back();
  };
  return (
    <Sheet title={existing ? t('editItem') : t('addStockItem')} footer={<PrimaryButton label={t('saveItem')} onPress={save} />}>
      <TextField nativeID="inv-name" label={t('itemName')} value={name} onChangeText={setName} error={error} />
      <TextField nativeID="inv-unit" label={t('unit')} hint={t('optional')} value={unit} onChangeText={setUnit} />
      <TextField nativeID="inv-qty" label={t('quantity')} value={quantity} onChangeText={setQuantity} keyboardType="numeric" />
      <TextField nativeID="inv-low" label={t('lowAt')} value={lowAt} onChangeText={setLowAt} keyboardType="numeric" />
      {properties.length > 1 ? (
        <View>
          <FieldLabel label={t('property')} />
          <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={setPropertyId} />
        </View>
      ) : null}
      {existing ? (
        <DeleteButton
          onDelete={() => {
            remove('inventory', existing.id, existing.name);
            router.back();
          }}
        />
      ) : null}
    </Sheet>
  );
}
