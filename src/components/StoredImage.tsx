import { Image, View, type ImageStyle, type StyleProp, type ViewStyle } from 'react-native';
import type { ReactNode } from 'react';

import type { Asset, Staff, StoredFile } from '@/data/types';
import { useFileUrl } from '@/sync/files';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';
import { assetIcon } from './assetIcons';
import { PhotoTile } from './more-ui';
import { Avatar } from './ui';

/** A stored photo (device copy or signed URL). Shows a soft placeholder while loading. */
export function StoredImage({ file, style, contain }: { file: StoredFile | undefined; style?: StyleProp<ImageStyle>; contain?: boolean }) {
  const { colors } = useTheme();
  const uri = useFileUrl(file);
  if (!uri) return <View style={[{ backgroundColor: colors.soft }, style as StyleProp<ViewStyle>]} />;
  return <Image source={{ uri }} style={style} resizeMode={contain ? 'contain' : 'cover'} />;
}

/** A staff member's photo, or their initials when there isn't one. */
export function StaffAvatar({ staff, size = 48 }: { staff: Pick<Staff, 'name' | 'hue' | 'photo'>; size?: number }) {
  if (staff.photo && (staff.photo.path || staff.photo.dataUrl)) {
    return <StoredImage file={staff.photo} style={{ width: size, height: size, borderRadius: size / 2 }} />;
  }
  return <Avatar name={staff.name} hue={staff.hue} size={size} />;
}

/** An asset's cover photo, or the soft gradient tile with its icon. Children are drawn on top (badges). */
export function AssetCover({ asset, height, children, style }: { asset: Asset; height: number; children?: ReactNode; style?: StyleProp<ViewStyle> }) {
  const cover = asset.photos?.[0];
  if (cover) {
    return (
      <View style={[{ height, borderRadius: RADIUS.photo, overflow: 'hidden' }, style]}>
        <StoredImage file={cover} style={{ width: '100%', height: '100%' }} />
        {children}
      </View>
    );
  }
  return (
    <PhotoTile icon={assetIcon(asset)} hue={asset.hue} height={height} style={style}>
      {children}
    </PhotoTile>
  );
}
