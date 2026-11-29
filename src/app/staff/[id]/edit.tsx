import { Redirect, useLocalSearchParams } from 'expo-router';

import { StaffForm } from '@/components/StaffForm';
import { useStaffMember } from '@/data/hooks';

export default function EditStaffScreen() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const staff = useStaffMember(id);
  if (!staff) return <Redirect href="/staff" />;
  return <StaffForm existing={staff} />;
}
