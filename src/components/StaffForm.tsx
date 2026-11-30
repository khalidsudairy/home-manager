import { useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DateField } from '@/components/DateField';
import { KIND_ICON } from '@/components/PropertySwitcher';
import { Sheet } from '@/components/Sheet';
import { StaffAvatar } from '@/components/StoredImage';
import { parseAmount } from '@/components/status';
import { AppText, ChoiceChips, FieldError, FieldLabel, Note, PrimaryButton, RoundButton, Row, SecondaryButton, TextField, TextLink } from '@/components/ui';
import type { PickedFile } from '@/lib/pickFiles';
import { pickFiles } from '@/lib/pickFiles';
import { deleteFile, saveFile } from '@/sync/files';
import { propertyLabel } from '@/data/hooks';
import { useStore, type StaffInput } from '@/data/store';
import { STAFF_ROLES, type Staff, type StaffRole } from '@/data/types';
import { useI18n } from '@/i18n';
import { addMonths, currentMonthKey, isValidISODate, monthKeyOf, todayISO } from '@/lib/dates';
import { sortedLevels } from '@/lib/payroll';

type Errors = Partial<Record<'name' | 'nationality' | 'startDate' | 'salary' | 'properties' | 'endDate', string>>;

export function StaffForm({ existing }: { existing?: Staff }) {
  const { t, money, month, isRTL } = useI18n();
  const router = useRouter();
  const properties = useStore((s) => s.properties);
  const activeProperty = useStore((s) => s.activeProperty);
  const addStaff = useStore((s) => s.addStaff);
  const updateStaff = useStore((s) => s.updateStaff);
  const put = useStore((s) => s.put);

  const levels = existing ? sortedLevels(existing) : [];
  const hasRaises = levels.length > 1;
  const defaultProperty = activeProperty !== 'all' ? activeProperty : properties[0]?.id;

  const [name, setName] = useState(existing?.name ?? '');
  const [role, setRole] = useState<StaffRole>(existing?.role ?? 'driver');
  const [nationality, setNationality] = useState(existing?.nationality ?? '');
  const [phone, setPhone] = useState(existing?.phone ?? '');
  const [startDate, setStartDate] = useState(existing?.startDate ?? todayISO());
  const [salary, setSalary] = useState(levels[0] ? String(levels[0].amount) : '');
  const [propertyIds, setPropertyIds] = useState<string[]>(existing?.propertyIds ?? (defaultProperty ? [defaultProperty] : []));
  const [mainPropertyId, setMainPropertyId] = useState(existing?.mainPropertyId ?? defaultProperty ?? '');
  const [status, setStatus] = useState<'active' | 'left'>(existing?.status ?? 'active');
  const [allowance, setAllowance] = useState(existing?.leaveAllowanceDays ? String(existing.leaveAllowanceDays) : '30');
  const [endDate, setEndDate] = useState(existing?.endDate ?? '');
  const [iqamaNumber, setIqamaNumber] = useState(existing?.iqama?.number ?? '');
  const [iqamaExpiry, setIqamaExpiry] = useState(existing?.iqama?.expiry ?? '');
  const [passportNumber, setPassportNumber] = useState(existing?.passport?.number ?? '');
  const [passportExpiry, setPassportExpiry] = useState(existing?.passport?.expiry ?? '');
  const [contractStart, setContractStart] = useState(existing?.contract?.start ?? '');
  const [contractEnd, setContractEnd] = useState(existing?.contract?.end ?? '');
  const [errors, setErrors] = useState<Errors>({});
  const [photoPick, setPhotoPick] = useState<PickedFile>();
  const [photoRemoved, setPhotoRemoved] = useState(false);
  const [photoError, setPhotoError] = useState<string>();
  const [saving, setSaving] = useState(false);
  // "Salary paid up to": for a new worker who started before this month, last month by default,
  // so months paid before the app don't all show as unpaid. Follows the start date until changed.
  const [paidPicked, setPaidPicked] = useState<{ value: string | undefined } | null>(existing ? { value: existing.paidThrough } : null);
  const startMonth = isValidISODate(startDate) ? monthKeyOf(startDate) : currentMonthKey();
  const lastMonth = addMonths(currentMonthKey(), -1);
  const paidThrough = paidPicked ? paidPicked.value : startMonth <= lastMonth ? lastMonth : undefined;
  const paidEarlier = () => {
    if (!paidThrough) return;
    const prev = addMonths(paidThrough, -1);
    setPaidPicked({ value: prev < startMonth ? undefined : prev });
  };
  const paidLater = () => {
    const next = paidThrough ? addMonths(paidThrough, 1) : startMonth;
    if (next <= currentMonthKey()) setPaidPicked({ value: next });
  };

  const toggleProperty = (id: string) => {
    setPropertyIds((cur) => {
      const next = cur.includes(id) ? cur.filter((p) => p !== id) : [...cur, id];
      if (!next.includes(mainPropertyId)) setMainPropertyId(next[0] ?? '');
      return next;
    });
  };

  const save = async () => {
    const e: Errors = {};
    if (!name.trim()) e.name = t('required');
    if (!nationality.trim()) e.nationality = t('required');
    if (!isValidISODate(startDate)) e.startDate = t('invalidDate');
    const amount = parseAmount(salary);
    if (!hasRaises && !(amount > 0)) e.salary = t('invalidAmount');
    if (propertyIds.length === 0) e.properties = t('pickAtLeastOne');
    if (status === 'left' && !isValidISODate(endDate)) e.endDate = t('invalidDate');
    setErrors(e);
    if (Object.keys(e).length) return;

    const input: StaffInput = {
      name,
      role,
      nationality,
      phone,
      startDate,
      salary: hasRaises ? levels[0].amount : amount,
      propertyIds,
      mainPropertyId: propertyIds.includes(mainPropertyId) ? mainPropertyId : propertyIds[0],
      status,
      endDate: status === 'left' ? endDate : undefined,
      leaveAllowanceDays: Number(allowance) > 0 ? Number(allowance) : undefined,
      paidThrough: paidThrough && paidThrough >= startMonth ? paidThrough : undefined,
      iqama: iqamaNumber.trim() && isValidISODate(iqamaExpiry) ? { number: iqamaNumber.trim(), expiry: iqamaExpiry } : undefined,
      passport: passportNumber.trim() && isValidISODate(passportExpiry) ? { number: passportNumber.trim(), expiry: passportExpiry } : undefined,
      contract: isValidISODate(contractStart) && isValidISODate(contractEnd) ? { start: contractStart, end: contractEnd } : undefined,
    };
    setSaving(true);
    const id = existing ? existing.id : addStaff(input);
    if (existing) updateStaff(existing.id, input);
    // Profile photo: upload (or keep on the device in sample-data mode), then attach to the record.
    if (photoPick || photoRemoved) {
      const latest = useStore.getState().staff.find((s) => s.id === id);
      if (latest) {
        if (latest.photo) await deleteFile(latest.photo);
        let photo = undefined;
        if (photoPick) {
          const res = await saveFile(photoPick, `staff/${id}`, `photo-${Date.now()}.jpg`);
          if (!res.ok) {
            setSaving(false);
            setPhotoError(res.error === 'tooLarge' ? t('fileTooLarge') : t('uploadFailed', { message: res.message ?? '' }));
            return;
          }
          photo = res.file;
        }
        put('staff', { ...latest, photo }, latest.name);
      }
    }
    setSaving(false);
    if (existing) router.back();
    else router.replace(`/staff/${id}`);
  };

  const pickPhoto = async (camera: boolean) => {
    const [f] = await pickFiles({ imagesOnly: true, camera });
    if (f) {
      setPhotoPick(f);
      setPhotoRemoved(false);
      setPhotoError(undefined);
    }
  };
  const previewPhoto = photoPick ? { dataUrl: photoPick.dataUrl } : photoRemoved ? undefined : existing?.photo;

  const chosen = properties.filter((p) => propertyIds.includes(p.id));

  return (
    <Sheet title={existing ? t('editStaffTitle') : t('newStaffTitle')} footer={<PrimaryButton label={t('save')} onPress={save} disabled={saving} />}>
      <AppText variant="h3">{t('sectionBasics')}</AppText>
      <Row gap={16}>
        <StaffAvatar staff={{ name: name || '?', hue: existing?.hue ?? 0, photo: previewPhoto }} size={72} />
        <View style={{ flex: 1, gap: 8 }}>
          <FieldLabel label={t('profilePhoto')} hint={t('optional')} />
          <Row gap={8} style={{ flexWrap: 'wrap' }}>
            <SecondaryButton label={previewPhoto ? t('changePhoto') : t('addPhotos')} icon="upload" onPress={() => pickPhoto(false)} />
            <SecondaryButton label={t('takePhoto')} icon="camera" onPress={() => pickPhoto(true)} />
          </Row>
          {previewPhoto ? <TextLink label={t('removePhoto')} onPress={() => { setPhotoPick(undefined); setPhotoRemoved(true); }} /> : null}
        </View>
      </Row>
      <FieldError message={photoError} />
      <TextField nativeID="staff-name" label={t('fullName')} value={name} onChangeText={setName} autoCapitalize="words" error={errors.name} />
      <View>
        <FieldLabel label={t('role')} />
        <ChoiceChips options={STAFF_ROLES.map((r) => ({ value: r, label: t(`role_${r}`) }))} value={role} onChange={setRole} />
      </View>
      <TextField nativeID="staff-nationality" label={t('nationality')} value={nationality} onChangeText={setNationality} autoCapitalize="words" error={errors.nationality} />
      <TextField nativeID="staff-phone" label={t('phone')} hint={t('optional')} value={phone} onChangeText={setPhone} keyboardType="phone-pad" />

      <AppText variant="h3" style={{ marginTop: 8 }}>
        {t('sectionWork')}
      </AppText>
      <DateField nativeID="staff-start" label={t('startDate')} value={startDate} onChange={setStartDate} error={errors.startDate} />
      {hasRaises ? (
        <Note>{`${t('startingSalary')}: ${money(levels[0].amount)} · ${t('segRaises')}: ${levels.length - 1}`}</Note>
      ) : (
        <TextField nativeID="staff-salary" label={t('startingMonthlySalary')} value={salary} onChangeText={setSalary} keyboardType="numeric" suffix={t('sar')} error={errors.salary} />
      )}
      <TextField nativeID="staff-allowance" label={t('leaveAllowance')} hint={t('leaveAllowanceHint')} value={allowance} onChangeText={setAllowance} keyboardType="numeric" />
      <View>
        <FieldLabel label={t('paidUpTo')} hint={t('paidUpToHint')} />
        <Row gap={12}>
          <RoundButton icon={isRTL ? 'chevronRight' : 'chevronLeft'} label={t('earlierMonth')} onPress={paidEarlier} variant="outline" />
          <AppText variant="bodyStrong" align="center" style={{ flex: 1 }}>
            {paidThrough && paidThrough >= startMonth ? month(paidThrough, 'long', true) : t('paidUpToNone')}
          </AppText>
          <RoundButton icon={isRTL ? 'chevronLeft' : 'chevronRight'} label={t('laterMonth')} onPress={paidLater} variant="outline" />
        </Row>
      </View>
      <View>
        <FieldLabel label={t('worksAtLabel')} />
        <ChoiceChips
          options={properties.map((p) => ({ value: p.id, label: propertyLabel(p, t), icon: KIND_ICON[p.kind] }))}
          value={propertyIds}
          onChange={toggleProperty}
        />
        <FieldError message={errors.properties} />
      </View>
      {chosen.length > 1 ? (
        <View>
          <FieldLabel label={t('mainProperty')} hint={t('mainPropertyHint')} />
          <ChoiceChips options={chosen.map((p) => ({ value: p.id, label: propertyLabel(p, t) }))} value={mainPropertyId} onChange={setMainPropertyId} />
        </View>
      ) : null}
      {existing ? (
        <View>
          <FieldLabel label={t('status')} />
          <ChoiceChips
            options={[
              { value: 'active' as const, label: t('status_active') },
              { value: 'left' as const, label: t('status_left') },
            ]}
            value={status}
            onChange={setStatus}
          />
        </View>
      ) : null}
      {status === 'left' ? <DateField nativeID="staff-end" label={t('lastDay')} value={endDate} onChange={setEndDate} error={errors.endDate} /> : null}

      <AppText variant="h3" style={{ marginTop: 8 }}>
        {t('sectionPapers')}
      </AppText>
      <TextField nativeID="staff-iqama" label={t('iqamaNumber')} hint={t('optional')} value={iqamaNumber} onChangeText={setIqamaNumber} keyboardType="numeric" />
      <DateField nativeID="staff-iqama-exp" label={t('iqamaExpiry')} value={iqamaExpiry} onChange={setIqamaExpiry} />
      <TextField nativeID="staff-passport" label={t('passportNumber')} hint={t('optional')} value={passportNumber} onChangeText={setPassportNumber} autoCapitalize="characters" />
      <DateField nativeID="staff-passport-exp" label={t('passportExpiry')} value={passportExpiry} onChange={setPassportExpiry} />
      <DateField nativeID="staff-contract-start" label={t('contractStart')} value={contractStart} onChange={setContractStart} />
      <DateField nativeID="staff-contract-end" label={t('contractEnd')} value={contractEnd} onChange={setContractEnd} />
    </Sheet>
  );
}
