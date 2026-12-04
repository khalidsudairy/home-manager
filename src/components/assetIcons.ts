import type { Asset, AssetType } from '@/data/types';

export const ASSET_ICON: Record<AssetType, string> = {
  vehicle: 'car',
  system: 'droplet',
  appliance: 'snowflake',
  electronics: 'tv',
  smartDevice: 'cpu',
  valuable: 'gem',
  property: 'home',
  other: 'box',
};

/** A more specific icon from the asset's name, falling back to its type. */
export function assetIcon(a: Asset): string {
  const n = a.name.toLowerCase();
  if (a.type === 'system') {
    if (n.includes('heater') || n.includes('solar')) return 'sun';
    if (n.includes('generator')) return 'bolt';
    if (n.includes('gate')) return 'lock';
  }
  if (a.type === 'appliance' && (n.includes('fridge') || n.includes('wash') || n.includes('oven') || n.includes('vacuum'))) return 'box';
  return ASSET_ICON[a.type];
}
