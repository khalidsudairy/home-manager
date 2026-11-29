import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { ScrollView, View } from 'react-native';

import { assetDateText, DOCUMENT_ICON, expiryText, toneForDays } from '@/components/status';
import { KeyValue, PhotoTile } from '@/components/more-ui';
import { AppText, Badge, Divider, IconTile, ListRow, MAX_CONTENT_WIDTH, Pad, PrimaryButton, Row, RoundButton, SecondaryButton, SectionHeader, StatStrip, TextField } from '@/components/ui';
import { useLabels, useMyName, useRole } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { daysBetween, todayISO } from '@/lib/dates';
import { assetDates, estimatedValue, jobLevel, latestKm, oilChangeDue, totalCostOfOwnership } from '@/lib/assets';
import { useInsets } from '@/lib/insets';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';
import { addAssetPhotos, AssetHero, AssetPhotoManager } from '@/components/AssetPhotos';

export default function AssetDetail() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const i18n = useI18n();
  const { t, money, date, number } = i18n;
  const { colors } = useTheme();
  const router = useRouter();
  const insets = useInsets();
  const labels = useLabels();
  const { isAdmin } = useRole();
  const myName = useMyName();
  const asset = useStore((s) => s.assets.find((a) => a.id === id));
  const cost = useStore((s) => s.assetCosts.find((c) => c.assetId === id));
  const expenses = useStore((s) => s.expenses);
  const jobs = useStore((s) => s.jobs);
  const jobLogs = useStore((s) => s.jobLogs);
  const documents = useStore((s) => s.documents);
  const events = useStore((s) => s.vehicleEvents);
  const shopping = useStore((s) => s.shopping);
  const put = useStore((s) => s.put);
  const [partName, setPartName] = useState('');
  const [partSpec, setPartSpec] = useState('');
  const [added, setAdded] = useState<string>();
  if (!asset) return <Redirect href="/assets" />;

  const today = todayISO();
  const go = (path: string) => router.push(path as never);
  const value = estimatedValue(asset, cost, today);
  const tco = totalCostOfOwnership(asset, cost, expenses, jobs, jobLogs);
  const dates = assetDates(asset, today);
  const myJobs = jobs.filter((j) => j.assetId === asset.id);
  const logs = jobLogs.filter((l) => myJobs.some((j) => j.id === l.jobId)).sort((a, b) => b.date.localeCompare(a.date));
  const linked = expenses.filter((e) => e.links?.assetId === asset.id).sort((a, b) => b.date.localeCompare(a.date)).slice(0, 10);
  const docs = documents.filter((d) => d.ownerType === 'asset' && d.ownerId === asset.id);
  const myEvents = events.filter((e) => e.assetId === asset.id).sort((a, b) => b.date.localeCompare(a.date));
  const v = asset.vehicle;
  const km = latestKm(asset);
  const oilDue = oilChangeDue(asset);

  const addPart = () => {
    if (!partName.trim()) return;
    put('assets', { ...asset, spareParts: [...(asset.spareParts ?? []), { id: newId('sp'), name: partName.trim(), spec: partSpec.trim() || undefined }] }, asset.name);
    setPartName('');
    setPartSpec('');
  };
  const partToShopping = (name: string) => {
    if (!shopping.some((s) => !s.done && s.name.toLowerCase() === name.toLowerCase())) {
      put('shopping', { id: newId('sh'), propertyId: asset.propertyId, name, addedByName: myName, done: false }, name);
    }
    setAdded(name);
  };
  const oilDone = () => {
    if (!v) return;
    put('assets', { ...asset, vehicle: { ...v, lastOil: { date: today, km: km ?? 0 } } }, asset.name);
  };

  return (
    <View style={{ flex: 1, backgroundColor: colors.bg }}>
      <ScrollView contentContainerStyle={{ paddingBottom: 40 }}>
        <View style={{ width: '100%', maxWidth: MAX_CONTENT_WIDTH, alignSelf: 'center' }}>
          <AssetHero
            asset={asset}
            height={250}
            topInset={insets.top}
            overlay={
              <Row style={{ position: 'absolute', top: insets.top + 10, start: 16, end: 16, justifyContent: 'space-between' }}>
                <RoundButton icon="chevronLeft" label={t('back')} variant="float" onPress={() => (router.canGoBack() ? router.back() : router.replace('/assets'))} />
                {isAdmin ? (
                  <Row gap={10}>
                    <RoundButton icon="camera" label={t('addPhotos')} variant="float" onPress={() => addAssetPhotos(asset, false, t)} />
                    <RoundButton icon="edit" label={t('editAsset')} variant="float" onPress={() => go(`/assets/${asset.id}/edit`)} />
                  </Row>
                ) : null}
              </Row>
            }
          />
          <View style={{ marginTop: -22, backgroundColor: colors.bg, borderTopLeftRadius: RADIUS.sheet, borderTopRightRadius: RADIUS.sheet, paddingTop: 22 }}>
            <Pad style={{ alignItems: 'center', gap: 4 }}>
              <AppText variant="h2" align="center">
                {asset.name}
              </AppText>
              <AppText variant="sub" color="muted" align="center">
                {[asset.brand, asset.model, asset.specs].filter(Boolean).join(' · ') || t(`type_${asset.type}`)}
              </AppText>
              <AppText variant="sub" color="muted" align="center">
                {[asset.location, labels.property(asset.propertyId)].filter(Boolean).join(' · ')}
              </AppText>
              <View style={{ marginTop: 6 }}>
                <Badge label={t(`astatus_${asset.status}`)} tone={asset.status === 'working' ? 'success' : asset.status === 'wishlist' ? 'neutral' : 'danger'} />
              </View>
            </Pad>

            <Pad style={{ marginTop: 18, gap: 12 }}>
              {isAdmin && asset.status !== 'wishlist' ? (
                <StatStrip
                  items={[
                    { label: t('valueNow'), value: value !== null ? money(value) : '—' },
                    { label: t('costOfOwnership'), value: tco ? money(tco) : '—' },
                    { label: t('warranty'), value: asset.warrantyEnd ? date(asset.warrantyEnd) : t('noWarranty'), tone: asset.warrantyEnd && asset.warrantyEnd < today ? 'danger' : undefined },
                  ]}
                />
              ) : null}
              {asset.status === 'wishlist' && asset.wishlist ? (
                <View>
                  {asset.wishlist.expectedPrice ? <KeyValue label={t('expectedPrice')} value={money(asset.wishlist.expectedPrice)} strong /> : null}
                  {asset.wishlist.link ? <KeyValue label={t('productLink')} value={asset.wishlist.link} /> : null}
                </View>
              ) : null}
              <PrimaryButton label={t('reportProblem')} icon="alert" onPress={() => go(`/reports/new?assetId=${asset.id}`)} />
            </Pad>

            <Pad>
              <AssetPhotoManager asset={asset} canEdit={isAdmin} />
              {dates.length > 0 ? (
                <>
                  <SectionHeader title={t('keyDates')} />
                  {dates.map((d, i) => (
                    <ListRow
                      key={d.kind}
                      divider={i > 0}
                      left={<IconTile icon={d.kind === 'oil' ? 'droplet' : d.kind === 'warranty' ? 'shield' : 'car'} tone={toneForDays(d.days) === 'success' ? 'neutral' : toneForDays(d.days)} />}
                      title={t(`date_${d.kind}`)}
                      subtitle={date(d.date)}
                      right={<Badge label={assetDateText(i18n, d.kind, d.days, d.date)} tone={toneForDays(d.days)} />}
                    />
                  ))}
                </>
              ) : null}

              {v ? (
                <>
                  <SectionHeader title={t('vehicleSection')} />
                  {v.plate ? <KeyValue label={t('plate')} value={v.plate} /> : null}
                  {v.vin ? <KeyValue label={t('vin')} value={v.vin} /> : null}
                  {v.driverStaffId ? <KeyValue label={t('driver')} value={labels.staffName(v.driverStaffId)} /> : null}
                  {v.insuranceCompany ? <KeyValue label={t('insuranceCompany')} value={v.insuranceCompany} /> : null}
                  <KeyValue label={t('mileage')} value={km !== undefined ? t('kmValue', { n: number(km) }) : '—'} strong />
                  {v.lastOil ? <KeyValue label={t('lastOilChange')} value={`${date(v.lastOil.date)} · ${t('kmValue', { n: number(v.lastOil.km) })}`} /> : null}
                  {oilDue ? <KeyValue label={t('date_oil')} value={date(oilDue)} tone={daysBetween(today, oilDue) < 0 ? 'danger' : undefined} /> : null}
                  <Row gap={10} style={{ marginTop: 10 }}>
                    <SecondaryButton label={t('addReading')} icon="plus" onPress={() => go(`/assets/${asset.id}/reading`)} style={{ flex: 1 }} />
                    <SecondaryButton label={t('oilDone')} icon="droplet" onPress={oilDone} style={{ flex: 1 }} />
                  </Row>
                  <SectionHeader title={t('finesAccidents')} action={t('add')} onAction={() => go(`/assets/${asset.id}/event`)} />
                  {myEvents.length === 0 ? (
                    <AppText variant="sub" color="muted">
                      {t('noHistory')}
                    </AppText>
                  ) : (
                    myEvents.map((e, i) => (
                      <ListRow key={e.id} divider={i > 0} left={<IconTile icon={e.kind === 'fine' ? 'receipt' : 'alert'} />} title={t(`ve_${e.kind}`)} subtitle={[date(e.date), e.note].filter(Boolean).join(' · ')} right={e.amount ? <AppText variant="bodyStrong" tabular>{money(e.amount)}</AppText> : undefined} />
                    ))
                  )}
                </>
              ) : null}

              {asset.smart ? (
                <>
                  <SectionHeader title={t('smartSection')} />
                  {asset.smart.app ? <KeyValue label={t('smartApp')} value={asset.smart.app} /> : null}
                  {asset.smart.hub ? <KeyValue label={t('smartHub')} value={asset.smart.hub} /> : null}
                </>
              ) : null}

              {asset.type !== 'vehicle' && asset.status !== 'wishlist' ? (
                <>
                  <SectionHeader title={t('spareParts')} />
                  {(asset.spareParts ?? []).map((p, i) => (
                    <ListRow
                      key={p.id}
                      divider={i > 0}
                      left={<IconTile icon="wrench" />}
                      title={p.name}
                      subtitle={p.spec}
                      right={<SecondaryButton label={t('addToShopping')} icon="cart" onPress={() => partToShopping([p.name, p.spec].filter(Boolean).join(' '))} />}
                    />
                  ))}
                  {added ? (
                    <AppText variant="caption" color="success" style={{ marginTop: 6 }}>
                      {`${t('addedToShopping')}: ${added}`}
                    </AppText>
                  ) : null}
                  {isAdmin ? (
                    <View style={{ gap: 10, marginTop: 10 }}>
                      <Row gap={10} align="flex-start">
                        <View style={{ flex: 1 }}>
                          <TextField nativeID="part-name" label={t('partName')} value={partName} onChangeText={setPartName} />
                        </View>
                        <View style={{ flex: 1 }}>
                          <TextField nativeID="part-spec" label={t('partSpec')} value={partSpec} onChangeText={setPartSpec} />
                        </View>
                      </Row>
                      <SecondaryButton label={t('addPart')} icon="plus" onPress={addPart} />
                    </View>
                  ) : null}
                </>
              ) : null}

              {isAdmin && asset.status !== 'wishlist' ? (
                <>
                  <SectionHeader title={t('maintenance')} action={t('add')} onAction={() => go(`/maintenance/new?assetId=${asset.id}`)} />
                  {myJobs.length === 0 && logs.length === 0 ? (
                    <AppText variant="sub" color="muted">
                      {t('noHistory')}
                    </AppText>
                  ) : null}
                  {myJobs.map((j, i) => {
                    const level = jobLevel(j, today);
                    const days = j.nextDue ? daysBetween(today, j.nextDue) : null;
                    return (
                      <ListRow
                        key={j.id}
                        divider={i > 0}
                        left={<IconTile icon="wrench" tone={level === 'overdue' ? 'danger' : level === 'soon' ? 'warning' : 'neutral'} />}
                        title={j.title}
                        subtitle={j.nextDue ? date(j.nextDue) : t(`jobStatus_${j.status}`)}
                        right={days !== null ? <Badge label={days < 0 ? i18n.plural('overdueDays', -days) : days === 0 ? t('dueToday') : i18n.plural('dueInDays', days)} tone={level === 'overdue' ? 'danger' : level === 'soon' ? 'warning' : 'neutral'} /> : undefined}
                        chevron
                        onPress={() => go(`/maintenance/${j.id}`)}
                      />
                    );
                  })}
                  {logs.slice(0, 5).map((l) => (
                    <ListRow key={l.id} divider left={<IconTile icon="history" />} title={myJobs.find((j) => j.id === l.jobId)?.title ?? ''} subtitle={[date(l.date), labels.provider(l.providerId)?.name, l.note].filter(Boolean).join(' · ')} right={l.cost ? <AppText variant="bodyStrong" tabular>{money(l.cost)}</AppText> : undefined} />
                  ))}

                  {linked.length > 0 ? (
                    <>
                      <SectionHeader title={t('linkedExpenses')} />
                      {linked.map((e, i) => (
                        <ListRow key={e.id} divider={i > 0} left={<IconTile icon={labels.categoryIcon(e.categoryId)} />} title={labels.store(e.storeId)?.name ?? e.note ?? labels.category(e.categoryId)} subtitle={date(e.date)} right={<AppText variant="bodyStrong" tabular>{money(e.amount)}</AppText>} onPress={() => go(`/expenses/${e.id}`)} />
                      ))}
                    </>
                  ) : null}

                  <SectionHeader title={t('documents')} action={t('add')} onAction={() => go(`/documents/new?ownerType=asset&ownerId=${asset.id}`)} />
                  {docs.length === 0 ? (
                    <AppText variant="sub" color="muted">
                      {t('noDocuments')}
                    </AppText>
                  ) : (
                    docs.map((d, i) => (
                      <ListRow key={d.id} divider={i > 0} onPress={() => go(`/documents/${d.id}`)} left={<IconTile icon={DOCUMENT_ICON[d.type]} />} title={d.name} subtitle={[t(`doc_${d.type}`), d.pages ? t('pagesCount', { n: d.pages }) : d.fileName, date(d.addedOn)].filter(Boolean).join(' · ')} right={d.expiry ? <Badge label={expiryText(i18n, daysBetween(today, d.expiry), d.expiry)} tone={toneForDays(daysBetween(today, d.expiry))} /> : undefined} />
                    ))
                  )}

                  <Divider style={{ marginTop: 20 }} />
                  <ListRow left={<IconTile icon="qr" />} title={t('qrSticker')} subtitle={t('qrStickerBody')} chevron onPress={() => go(`/assets/${asset.id}/sticker`)} />
                </>
              ) : null}
            </Pad>
          </View>
        </View>
      </ScrollView>
    </View>
  );
}
