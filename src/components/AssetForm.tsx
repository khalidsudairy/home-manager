import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { ASSET_ICON } from './assetIcons';
import { DateField } from './DateField';
import { DeleteButton } from './more-ui';
import { KIND_ICON } from './PropertySwitcher';
import { Sheet } from './Sheet';
import { parseAmount } from './status';
import { AppText, ChoiceChips, FieldLabel, PrimaryButton, TextField } from './ui';
import { propertyLabel } from '@/data/hooks';
import { newId, useStore } from '@/data/store';
import { ASSET_STATUSES, ASSET_TYPES, type Asset, type AssetStatus, type AssetType } from '@/data/types';
import { useI18n } from '@/i18n';
import { isValidISODate } from '@/lib/dates';

export function AssetForm({ existing }: { existing?: Asset }) {
  const { t } = useI18n();
  const router = useRouter();
  const properties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const staff = useStore((s) => s.staff);
  const assets = useStore((s) => s.assets);
  const cost = useStore((s) => s.assetCosts.find((c) => c.assetId === existing?.id));
  const put = useStore((s) => s.put);
  const remove = useStore((s) => s.remove);
  const v = existing?.vehicle;

  const [type, setType] = useState<AssetType>(existing?.type ?? 'appliance');
  const [name, setName] = useState(existing?.name ?? '');
  const [propertyId, setPropertyId] = useState(existing?.propertyId ?? (activeProperty !== 'all' ? activeProperty : properties[0]?.id ?? ''));
  const [status, setStatus] = useState<AssetStatus>(existing?.status ?? 'working');
  const [location, setLocation] = useState(existing?.location ?? '');
  const [brand, setBrand] = useState(existing?.brand ?? '');
  const [model, setModel] = useState(existing?.model ?? '');
  const [serial, setSerial] = useState(existing?.serial ?? '');
  const [specs, setSpecs] = useState(existing?.specs ?? '');
  const [purchaseDate, setPurchaseDate] = useState(existing?.purchaseDate ?? '');
  const [price, setPrice] = useState(cost?.purchasePrice ? String(cost.purchasePrice) : '');
  const [warrantyEnd, setWarrantyEnd] = useState(existing?.warrantyEnd ?? '');
  const [lifeYears, setLifeYears] = useState(existing?.lifeYears ? String(existing.lifeYears) : '');
  const [notes, setNotes] = useState(existing?.notes ?? '');
  const [plate, setPlate] = useState(v?.plate ?? '');
  const [vin, setVin] = useState(v?.vin ?? '');
  const [istimara, setIstimara] = useState(v?.istimaraExpiry ?? '');
  const [insCompany, setInsCompany] = useState(v?.insuranceCompany ?? '');
  const [insExpiry, setInsExpiry] = useState(v?.insuranceExpiry ?? '');
  const [fahas, setFahas] = useState(v?.fahasExpiry ?? '');
  const [oilKm, setOilKm] = useState(v?.oilEveryKm ? String(v.oilEveryKm) : '5000');
  const [oilMonths, setOilMonths] = useState(v?.oilEveryMonths ? String(v.oilEveryMonths) : '6');
  const [driver, setDriver] = useState(v?.driverStaffId ?? '');
  const [app, setApp] = useState(existing?.smart?.app ?? '');
  const [hub, setHub] = useState(existing?.smart?.hub ?? '');
  const [expected, setExpected] = useState(existing?.wishlist?.expectedPrice ? String(existing.wishlist.expectedPrice) : '');
  const [link, setLink] = useState(existing?.wishlist?.link ?? '');
  const [error, setError] = useState<string>();

  const optDate = (d: string) => (isValidISODate(d) ? d : undefined);

  const save = () => {
    if (!name.trim()) return setError(t('required'));
    const id = existing?.id ?? newId('as');
    const asset: Asset = {
      ...(existing ?? {}),
      id,
      propertyId,
      type,
      name: name.trim(),
      status,
      location: location.trim() || undefined,
      brand: brand.trim() || undefined,
      model: model.trim() || undefined,
      serial: serial.trim() || undefined,
      specs: specs.trim() || undefined,
      purchaseDate: optDate(purchaseDate),
      warrantyEnd: optDate(warrantyEnd),
      lifeYears: Number(lifeYears) > 0 ? Number(lifeYears) : undefined,
      notes: notes.trim() || undefined,
      vehicle:
        type === 'vehicle'
          ? {
              ...(v ?? { mileage: [] }),
              plate: plate.trim() || undefined,
              vin: vin.trim() || undefined,
              istimaraExpiry: optDate(istimara),
              insuranceCompany: insCompany.trim() || undefined,
              insuranceExpiry: optDate(insExpiry),
              fahasExpiry: optDate(fahas),
              oilEveryKm: Number(oilKm) > 0 ? Number(oilKm) : undefined,
              oilEveryMonths: Number(oilMonths) > 0 ? Number(oilMonths) : undefined,
              driverStaffId: driver || undefined,
            }
          : undefined,
      smart: type === 'smartDevice' ? { app: app.trim() || undefined, hub: hub.trim() || undefined } : undefined,
      wishlist: status === 'wishlist' ? { expectedPrice: parseAmount(expected) > 0 ? parseAmount(expected) : undefined, link: link.trim() || undefined } : undefined,
      hue: existing?.hue ?? assets.length % 8,
    };
    put('assets', asset, asset.name);
    const p = parseAmount(price);
    if (p > 0 || cost) put('assetCosts', { ...(cost ?? {}), id: cost?.id ?? newId('ac'), assetId: id, purchasePrice: p > 0 ? p : undefined }, asset.name);
    if (existing) router.back();
    else router.replace(`/assets/${id}`);
  };

  const drivers = staff.filter((s) => s.status === 'active' && (s.role === 'driver' || s.propertyIds.includes(propertyId)));

  return (
    <Sheet title={existing ? t('editAsset') : t('addAsset')} footer={<PrimaryButton label={t('saveAsset')} onPress={save} />}>
      <View>
        <FieldLabel label={t('assetType')} />
        <ChoiceChips options={ASSET_TYPES.map((x) => ({ value: x, label: t(`type_${x}`), icon: ASSET_ICON[x] }))} value={type} onChange={setType} />
      </View>
      <TextField nativeID="asset-name" label={t('assetName')} value={name} onChangeText={setName} error={error} />
      <View>
        <FieldLabel label={t('property')} />
        <ChoiceChips options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))} value={propertyId} onChange={setPropertyId} />
      </View>
      <View>
        <FieldLabel label={t('status')} />
        <ChoiceChips options={ASSET_STATUSES.map((x) => ({ value: x, label: t(`astatus_${x}`) }))} value={status} onChange={setStatus} />
      </View>
      <TextField nativeID="asset-location" label={t('location')} hint={t('optional')} value={location} onChangeText={setLocation} />
      <TextField nativeID="asset-brand" label={t('brand')} hint={t('optional')} value={brand} onChangeText={setBrand} />
      <TextField nativeID="asset-model" label={t('model')} hint={t('optional')} value={model} onChangeText={setModel} />
      <TextField nativeID="asset-specs" label={t('specs')} hint={t('optional')} value={specs} onChangeText={setSpecs} />
      {status === 'wishlist' ? (
        <>
          <TextField nativeID="asset-expected" label={t('expectedPrice')} value={expected} onChangeText={setExpected} keyboardType="numeric" suffix={t('sar')} />
          <TextField nativeID="asset-link" label={t('productLink')} hint={t('optional')} value={link} onChangeText={setLink} autoCapitalize="none" />
        </>
      ) : (
        <>
          <TextField nativeID="asset-serial" label={t('serial')} hint={t('optional')} value={serial} onChangeText={setSerial} autoCapitalize="characters" />
          <DateField nativeID="asset-bought" label={t('purchaseDate')} hint={t('optional')} value={purchaseDate} onChange={setPurchaseDate} />
          <TextField nativeID="asset-price" label={t('purchasePrice')} hint={t('optional')} value={price} onChangeText={setPrice} keyboardType="numeric" suffix={t('sar')} />
          <DateField nativeID="asset-warranty" label={t('warrantyEnd')} hint={t('optional')} value={warrantyEnd} onChange={setWarrantyEnd} />
          <TextField nativeID="asset-life" label={t('lifeYears')} hint={t('optional')} value={lifeYears} onChangeText={setLifeYears} keyboardType="numeric" />
        </>
      )}
      {type === 'vehicle' ? (
        <>
          <AppText variant="h3" style={{ marginTop: 8 }}>
            {t('vehicleSection')}
          </AppText>
          <TextField nativeID="veh-plate" label={t('plate')} value={plate} onChangeText={setPlate} />
          <TextField nativeID="veh-vin" label={t('vin')} hint={t('optional')} value={vin} onChangeText={setVin} autoCapitalize="characters" />
          <DateField nativeID="veh-istimara" label={t('istimaraExpiry')} value={istimara} onChange={setIstimara} />
          <TextField nativeID="veh-ins-co" label={t('insuranceCompany')} hint={t('optional')} value={insCompany} onChangeText={setInsCompany} />
          <DateField nativeID="veh-ins" label={t('insuranceExpiry')} value={insExpiry} onChange={setInsExpiry} />
          <DateField nativeID="veh-fahas" label={t('fahasExpiry')} value={fahas} onChange={setFahas} />
          <TextField nativeID="veh-oil-km" label={t('oilEveryKm')} value={oilKm} onChangeText={setOilKm} keyboardType="numeric" />
          <TextField nativeID="veh-oil-mo" label={t('oilEveryMonths')} value={oilMonths} onChangeText={setOilMonths} keyboardType="numeric" />
          {drivers.length ? (
            <View>
              <FieldLabel label={t('driver')} hint={t('optional')} />
              <ChoiceChips options={drivers.map((s) => ({ value: s.id, label: s.name }))} value={driver} onChange={(x) => setDriver(x === driver ? '' : x)} />
            </View>
          ) : null}
        </>
      ) : null}
      {type === 'smartDevice' ? (
        <>
          <TextField nativeID="smart-app" label={t('smartApp')} hint={t('optional')} value={app} onChangeText={setApp} />
          <TextField nativeID="smart-hub" label={t('smartHub')} hint={t('optional')} value={hub} onChangeText={setHub} />
        </>
      ) : null}
      <TextField nativeID="asset-notes" label={t('notes')} hint={t('optional')} value={notes} onChangeText={setNotes} multiline />
      {existing ? (
        <DeleteButton
          onDelete={() => {
            remove('assets', existing.id, existing.name);
            if (cost) remove('assetCosts', cost.id);
            router.replace('/assets');
          }}
        />
      ) : null}
    </Sheet>
  );
}
