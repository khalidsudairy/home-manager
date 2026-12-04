// Shopping list and stock. Staff see this as a tab; Admins open it from More.
import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { Icon } from '@/components/Icon';
import { Card, CorrectedFrom, Stepper } from '@/components/more-ui';
import { PropertyButton } from '@/components/PropertySwitcher';
import { AppText, Badge, IconTile, ListRow, Note, Pad, PrimaryButton, Row, RoundButton, Screen, SecondaryButton, Tap, TextField, UnderlineTabs } from '@/components/ui';
import { useLabels, useMyName, useRole } from '@/data/hooks';
import { addToShoppingIfMissing, hoursSince, lastStockCheck, requestStockCheck, setStockQuantity } from '@/data/inventory';
import { atProperty, newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { bestMatch } from '@/lib/match';
import { autocorrect } from '@/sync/autocorrect';
import { useTheme } from '@/theme/ThemeProvider';

type Segment = 'list' | 'stock';

export default function ShoppingScreen() {
  const { t, plural } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const labels = useLabels();
  const { isAdmin, isStaff, me } = useRole();
  const myName = useMyName();
  const active = useStore((s) => s.activeProperty);
  const properties = useStore((s) => s.properties);
  const shopping = useStore((s) => s.shopping);
  const inventory = useStore((s) => s.inventory);
  useStore((s) => s.stockChecks); // re-render when a check is recorded
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const [segment, setSegment] = useState<Segment>('list');
  const [text, setText] = useState('');
  const [qty, setQty] = useState('');
  const [message, setMessage] = useState<string>();

  const myProperties = isStaff && me ? me.propertyIds : properties.map((p) => p.id);
  const inScope = <T extends { propertyId: string }>(x: T) => myProperties.includes(x.propertyId) && atProperty(x, active);
  const list = shopping.filter(inScope);
  const open = list.filter((x) => !x.done);
  const bought = list.filter((x) => x.done);
  const stock = inventory.filter(inScope).sort((a, b) => Number(a.quantity > a.lowAt) - Number(b.quantity > b.lowAt) || a.name.localeCompare(b.name));
  const low = stock.filter((i) => i.quantity <= i.lowAt);
  const targetProperty = active !== 'all' ? active : myProperties[0] ?? properties[0]?.id ?? '';
  const check = lastStockCheck(active === 'all' ? 'all' : active);

  const checkLine = () => {
    if (!check) return { text: t('neverChecked'), stale: true };
    const h = hoursSince(check.at);
    if (h < 1) return { text: t('justNow', { name: check.byName }), stale: false };
    if (h < 48) return { text: t('stockCheckedAgo', { ago: plural('hours', h), name: check.byName }), stale: false };
    const d = Math.floor(h / 24);
    return { text: d >= 3 ? t('stockStale', { ago: plural('days', d) }) : t('stockCheckedAgo', { ago: plural('days', d), name: check.byName }), stale: d >= 3 };
  };
  const line = checkLine();

  const addItem = async () => {
    const typed = text.trim();
    if (!typed) return;
    const known = [...inventory.filter((i) => i.propertyId === targetProperty).map((i) => i.name), ...open.map((o) => o.name)];
    const fixed = await autocorrect(typed, known);
    const already = open.find((o) => o.propertyId === targetProperty && o.name.toLowerCase() === fixed.text.toLowerCase());
    if (already) {
      setMessage(t('alreadyOnList', { name: already.name }));
    } else {
      const inv = bestMatch(fixed.text, inventory.filter((i) => i.propertyId === targetProperty), (i) => [i.name], 0.85)?.item;
      put('shopping', { id: newId('sh'), propertyId: targetProperty, name: fixed.text, nameOriginal: fixed.original, quantity: qty.trim() || undefined, addedByName: myName, done: false, inventoryItemId: inv?.id }, fixed.text);
      setMessage(fixed.original ? t('matchedExisting', { typed, name: fixed.text }) : undefined);
    }
    setText('');
    setQty('');
  };

  const goingShopping = () => {
    const who = requestStockCheck(targetProperty, t('stockCheckTask'));
    setMessage(who ? t('stockCheckRequested', { name: who.name }) : t('noStockChecker'));
  };

  return (
    <Screen>
      <Pad style={{ paddingTop: 8, paddingBottom: 10 }}>
        <Row style={{ justifyContent: 'space-between', flexWrap: 'wrap' }} gap={10}>
          <AppText variant="title">{t('shoppingAndStock')}</AppText>
          <Row gap={8}>
            <PropertyButton />
            {isAdmin ? <RoundButton icon="chevronLeft" label={t('back')} variant="outline" onPress={() => (router.canGoBack() ? router.back() : router.navigate('/more'))} /> : null}
          </Row>
        </Row>
      </Pad>
      <View style={{ marginTop: 4 }}>
        <UnderlineTabs<Segment>
          value={segment}
          onChange={setSegment}
          items={[
            { value: 'list', label: t('segShopping'), icon: 'cart' },
            { value: 'stock', label: t('segStock'), icon: 'box' },
          ]}
        />
      </View>
      <Pad style={{ paddingTop: 16, gap: 14 }}>
        <Card soft>
          <Row gap={12}>
            <IconTile icon="clipboard" tone={line.stale ? 'warning' : 'success'} />
            <View style={{ flex: 1 }}>
              <AppText variant="subStrong">{line.text}</AppText>
            </View>
          </Row>
          <Row gap={10}>
            {isAdmin ? <SecondaryButton label={t('imGoingShopping')} icon="cart" onPress={goingShopping} style={{ flex: 1 }} /> : null}
            <SecondaryButton label={t('countStock')} icon="clipboard" onPress={() => router.push(`/inventory/count?propertyId=${targetProperty}`)} style={{ flex: 1 }} />
          </Row>
        </Card>
        {message ? <Note>{message}</Note> : null}

        {segment === 'list' ? (
          <>
            <Row gap={10} align="flex-end">
              <View style={{ flex: 1 }}>
                <TextField nativeID="shop-add" label={t('addItemPlaceholder')} value={text} onChangeText={setText} />
              </View>
              <View style={{ width: 84 }}>
                <TextField nativeID="shop-qty" label={t('quantityPlaceholder')} value={qty} onChangeText={setQty} />
              </View>
            </Row>
            <PrimaryButton label={t('add')} icon="plus" onPress={addItem} />
            {open.length === 0 ? (
              <AppText variant="sub" color="muted">
                {t('listEmpty')}
              </AppText>
            ) : null}
            <View>
              {open.map((item, i) => (
                <ListRow
                  key={item.id}
                  divider={i > 0}
                  left={
                    <Tap onPress={() => put('shopping', { ...item, done: true }, item.name)} accessibilityLabel={t('bought')}>
                      <View style={{ width: 28, height: 28, borderRadius: 8, borderWidth: 2, borderColor: colors.lineStrong }} />
                    </Tap>
                  }
                  title={item.quantity ? `${item.name} · ${item.quantity}` : item.name}
                  subtitle={[t('addedBy', { name: item.addedByName === 'You' ? t('you') : item.addedByName }), active === 'all' && properties.length > 1 ? labels.property(item.propertyId) : null].filter(Boolean).join(' · ')}
                  below={<CorrectedFrom original={item.nameOriginal} />}
                />
              ))}
            </View>
            {bought.length ? (
              <View>
                {bought.map((item, i) => (
                  <ListRow
                    key={item.id}
                    divider={i > 0}
                    left={
                      <Tap onPress={() => put('shopping', { ...item, done: false }, item.name)} accessibilityLabel={item.name}>
                        <View style={{ width: 28, height: 28, borderRadius: 8, backgroundColor: colors.ink, alignItems: 'center', justifyContent: 'center' }}>
                          <Icon name="check" size={16} color={colors.bg} strokeWidth={3} />
                        </View>
                      </Tap>
                    }
                    title={item.name}
                    subtitle={t('bought')}
                  />
                ))}
                <SecondaryButton label={t('clearBought')} icon="trash" onPress={() => bought.forEach((b) => remove('shopping', b.id, b.name))} style={{ marginTop: 10 }} />
              </View>
            ) : null}
          </>
        ) : (
          <>
            {low.length ? <SecondaryButton label={t('addLowToList')} icon="cart" onPress={() => low.forEach((i) => addToShoppingIfMissing(i, myName))} /> : null}
            <View>
              {stock.map((item, i) => (
                <ListRow
                  key={item.id}
                  divider={i > 0}
                  title={item.name}
                  subtitle={[item.unit, `${t('lowAt')} ${item.lowAt}`, active === 'all' ? labels.property(item.propertyId) : null].filter(Boolean).join(' · ')}
                  below={item.quantity <= item.lowAt ? <View style={{ marginTop: 4 }}><Badge label={t('lowStock')} tone="warning" /></View> : undefined}
                  onPress={isAdmin ? () => router.push(`/inventory/new?id=${item.id}`) : undefined}
                  right={<Stepper value={item.quantity} onChange={(v) => setStockQuantity(item, v, myName)} />}
                />
              ))}
            </View>
            {isAdmin ? <PrimaryButton label={t('addStockItem')} icon="plus" onPress={() => router.push('/inventory/new')} /> : null}
          </>
        )}
      </Pad>
    </Screen>
  );
}
