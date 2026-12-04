import { ScrollView, View } from 'react-native';

import { useStore } from '@/data/store';
import type { Store } from '@/data/types';
import { useI18n } from '@/i18n';
import { bestMatch } from '@/lib/match';
import { useTheme } from '@/theme/ThemeProvider';
import { SCREEN_PADDING } from '@/theme/tokens';
import { ColorTile } from './more-ui';
import { AppText, FieldLabel, SecondaryButton, Tap, TextField } from './ui';

/**
 * Pick a store by typing. Known stores (and their other spellings) match automatically;
 * an unknown name can be added as a new store on the spot.
 */
export function StorePicker({
  query,
  onQuery,
  selectedId,
  onSelect,
  onCreate,
}: {
  query: string;
  onQuery: (q: string) => void;
  selectedId?: string;
  onSelect: (store: Store | undefined) => void;
  onCreate: (name: string) => void;
}) {
  const { t } = useI18n();
  const { colors } = useTheme();
  const stores = useStore((s) => s.stores);
  const q = query.trim().toLowerCase();
  const filtered = q ? stores.filter((s) => s.name.toLowerCase().includes(q) || (s.aliases ?? []).some((a) => a.toLowerCase().includes(q))) : stores;
  const match = q && filtered.length === 0 ? bestMatch(query, stores, (s) => [s.name, ...(s.aliases ?? [])]) : null;
  const shown = (match ? [match.item] : filtered).slice(0, 12);
  const exact = stores.some((s) => s.name.toLowerCase() === q);
  return (
    <View>
      <FieldLabel label={t('store')} />
      <TextField nativeID="store-search" label={t('storeSearch')} value={query} onChangeText={(v) => { onQuery(v); if (selectedId) onSelect(undefined); }} autoCapitalize="words" />
      <ScrollView horizontal showsHorizontalScrollIndicator={false} style={{ marginHorizontal: -SCREEN_PADDING, marginTop: 10 }} contentContainerStyle={{ paddingHorizontal: SCREEN_PADDING, gap: 10 }}>
        {shown.map((s) => {
          const on = s.id === selectedId;
          return (
            <Tap key={s.id} onPress={() => onSelect(on ? undefined : s)} accessibilityLabel={s.name}>
              <View style={{ width: 84, alignItems: 'center', gap: 6, padding: 6, borderRadius: 14, borderWidth: on ? 2 : 1, borderColor: on ? colors.ink : 'transparent' }}>
                <ColorTile icon={s.icon} color={s.color} size={44} />
                <AppText variant="caption" align="center" numberOfLines={1}>
                  {s.name}
                </AppText>
              </View>
            </Tap>
          );
        })}
      </ScrollView>
      {match && !selectedId ? (
        <AppText variant="caption" color="muted" weight={500} style={{ marginTop: 6 }}>
          {t('storeMatched', { store: match.item.name })}
        </AppText>
      ) : null}
      {q && !exact && !selectedId ? <SecondaryButton label={t('addAsNewStore', { name: query.trim() })} icon="plus" onPress={() => onCreate(query.trim())} style={{ marginTop: 10 }} /> : null}
    </View>
  );
}
