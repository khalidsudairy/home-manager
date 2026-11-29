import { Redirect, useLocalSearchParams } from 'expo-router';

import { AssetForm } from '@/components/AssetForm';
import { useStore } from '@/data/store';

export default function EditAsset() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const asset = useStore((s) => s.assets.find((a) => a.id === id));
  if (!asset) return <Redirect href="/assets" />;
  return <AssetForm existing={asset} />;
}
