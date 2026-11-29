// Add (/stores/edit/new) or edit a store: name, icon, color, default category, VAT number, other spellings.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { ColorTile, DeleteButton } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { ChoiceChips, FieldLabel, PrimaryButton, Tap, TextField } from '@/components/ui';
import { useLabels } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';

const ICONS = ['cart', 'utensils', 'pulse', 'fuel', 'wrench', 'box', 'leaf', 'smile', 'bolt', 'tv', 'gift', 'tag'];
const COLORS = ['#2F8F5B', '#2C5AA0', '#C0392B', '#D9822B', '#1F7A8C', '#6B4FA0', '#5B6770', '#B4472E', '#D62828', '#4F7A47', '#C41E3A', '#222222'];

export default function StoreForm() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const labels = useLabels();
  const categories = useStore((s) => s.categories);
  const existing = useStore((s) => s.stores.find((x) => x.id === id));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const isNew = id === 'new';
  const [name, setName] = useState(existing?.name ?? '');
  const [icon, setIcon] = useState(existing?.icon ?? 'cart');
  const [color, setColor] = useState(existing?.color ?? COLORS[0]);
  const [categoryId, setCategoryId] = useState(existing?.defaultCategoryId ?? 'cat-groceries');
  const [vatNumber, setVatNumber] = useState(existing?.vatNumber ?? '');
  const [aliases, setAliases] = useState((existing?.aliases ?? []).join(', '));
  const [error, setError] = useState<string>();
  if (!isNew && !existing) return <Redirect href="/expenses" />;

  const save = () => {
    if (!name.trim()) return setError(t('required'));
    put(
      'stores',
      {
        ...(existing ?? {}),
        id: existing?.id ?? newId('st'),
        name: name.trim(),
        icon,
        color,
        defaultCategoryId: categoryId,
        vatNumber: vatNumber.trim() || undefined,
        aliases: aliases.split(',').map((a) => a.trim()).filter(Boolean),
      },
      name,
    );
    router.back();
  };

  return (
    <Sheet title={isNew ? t('newStore') : name || t('store')} footer={<PrimaryButton label={t('saveStore')} onPress={save} />}>
      <View style={{ alignItems: 'center' }}>
        <ColorTile icon={icon} color={color} size={72} />
      </View>
      <TextField nativeID="store-name" label={t('storeName')} value={name} onChangeText={setName} autoCapitalize="words" error={error} />
      <View>
        <FieldLabel label={t('iconLabel')} />
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          {ICONS.map((i) => (
            <Tap key={i} onPress={() => setIcon(i)} accessibilityLabel={i}>
              <View style={{ padding: 3, borderRadius: 14, borderWidth: 2, borderColor: i === icon ? colors.ink : 'transparent' }}>
                <ColorTile icon={i} color={i === icon ? color : colors.muted} size={40} />
              </View>
            </Tap>
          ))}
        </View>
      </View>
      <View>
        <FieldLabel label={t('colorLabel')} />
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          {COLORS.map((c) => (
            <Tap key={c} onPress={() => setColor(c)} accessibilityLabel={c}>
              <View style={{ padding: 3, borderRadius: 20, borderWidth: 2, borderColor: c === color ? colors.ink : 'transparent' }}>
                <View style={{ width: 30, height: 30, borderRadius: 15, backgroundColor: c }} />
              </View>
            </Tap>
          ))}
        </View>
      </View>
      <View>
        <FieldLabel label={t('defaultCategory')} />
        <ChoiceChips options={categories.map((c) => ({ value: c.id, label: labels.category(c.id), icon: c.icon }))} value={categoryId} onChange={setCategoryId} />
      </View>
      <TextField nativeID="store-vat" label={t('vatNumber')} hint={t('optional')} value={vatNumber} onChangeText={setVatNumber} keyboardType="numeric" />
      <TextField nativeID="store-aliases" label={t('otherNames')} hint={t('otherNamesHint')} value={aliases} onChangeText={setAliases} />
      {existing ? (
        <DeleteButton
          onDelete={() => {
            remove('stores', existing.id, existing.name);
            router.back();
          }}
        />
      ) : null}
    </Sheet>
  );
}
