// Asset photos: the swipeable hero at the top of an asset page, and the section to add, reorder and remove photos.
import { useState, type ReactNode } from 'react';
import { ScrollView, View } from 'react-native';

import { newId, useStore } from '@/data/store';
import type { Asset, AssetPhoto } from '@/data/types';
import { useI18n } from '@/i18n';
import { todayISO } from '@/lib/dates';
import { pickFiles } from '@/lib/pickFiles';
import { deleteFile, saveFile } from '@/sync/files';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';
import { assetIcon } from './assetIcons';
import { Icon } from './Icon';
import { PhotoTile } from './more-ui';
import { StoredImage } from './StoredImage';
import { AppText, FieldError, Row, SecondaryButton, SectionHeader, Tap } from './ui';

/** Full-width hero: swipe through photos, or the gradient tile when there are none. `overlay` holds the floating buttons. */
export function AssetHero({ asset, height, topInset, overlay }: { asset: Asset; height: number; topInset: number; overlay: ReactNode }) {
  const [width, setWidth] = useState(0);
  const [index, setIndex] = useState(0);
  const photos = asset.photos ?? [];
  if (photos.length === 0) {
    return (
      <PhotoTile icon={assetIcon(asset)} hue={asset.hue} height={height + topInset} style={{ borderRadius: 0, paddingTop: topInset }}>
        {overlay}
      </PhotoTile>
    );
  }
  return (
    <View style={{ height: height + topInset }} onLayout={(e) => setWidth(e.nativeEvent.layout.width)}>
      {width > 0 ? (
        <ScrollView
          horizontal
          pagingEnabled
          showsHorizontalScrollIndicator={false}
          onScroll={(e) => setIndex(Math.round(e.nativeEvent.contentOffset.x / Math.max(width, 1)))}
          scrollEventThrottle={32}
        >
          {photos.map((p) => (
            <StoredImage key={p.id} file={p} style={{ width, height: height + topInset }} />
          ))}
        </ScrollView>
      ) : null}
      {photos.length > 1 ? (
        <View style={{ position: 'absolute', end: 16, bottom: 34, backgroundColor: 'rgba(34,34,34,0.7)', borderRadius: 8, paddingHorizontal: 10, paddingVertical: 4 }}>
          <AppText variant="caption" style={{ color: '#FFFFFF' }} tabular>
            {`${Math.min(index + 1, photos.length)} / ${photos.length}`}
          </AppText>
        </View>
      ) : null}
      {overlay}
    </View>
  );
}

/** Add photos to an asset (from the library or the camera). Returns an error message or null. */
export async function addAssetPhotos(asset: Asset, camera: boolean, t: ReturnType<typeof useI18n>['t']): Promise<string | null> {
  const picked = await pickFiles({ imagesOnly: true, multiple: !camera, camera });
  if (!picked.length) return null;
  const added: AssetPhoto[] = [];
  for (const f of picked) {
    const id = newId('ph');
    const res = await saveFile(f, `assets/${asset.id}`, `${id}.jpg`);
    if (!res.ok) return res.error === 'tooLarge' ? t('fileTooLarge') : t('uploadFailed', { message: res.message ?? '' });
    added.push({ id, addedOn: todayISO(), ...res.file });
  }
  const latest = useStore.getState().assets.find((a) => a.id === asset.id) ?? asset;
  useStore.getState().put('assets', { ...latest, photos: [...(latest.photos ?? []), ...added] }, latest.name);
  return null;
}

/** Photos section on the asset page: thumbnails, make cover, remove, add. */
export function AssetPhotoManager({ asset, canEdit }: { asset: Asset; canEdit: boolean }) {
  const { t } = useI18n();
  const { colors } = useTheme();
  const put = useStore((s) => s.put);
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const photos = asset.photos ?? [];

  const add = async (camera: boolean) => {
    setBusy(true);
    setError((await addAssetPhotos(asset, camera, t)) ?? undefined);
    setBusy(false);
  };
  const makeCover = (p: AssetPhoto) => put('assets', { ...asset, photos: [p, ...photos.filter((x) => x.id !== p.id)] }, asset.name);
  const removePhoto = async (p: AssetPhoto) => {
    await deleteFile(p);
    put('assets', { ...asset, photos: photos.filter((x) => x.id !== p.id) }, asset.name);
  };

  return (
    <View>
      <SectionHeader title={t('photos')} />
      {photos.length === 0 ? (
        <AppText variant="sub" color="muted">
          {t('noPhotos')}
        </AppText>
      ) : (
        <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
          {photos.map((p, i) => (
            <View key={p.id} style={{ width: 96, gap: 6 }}>
              <View style={{ width: 96, height: 96, borderRadius: RADIUS.tile, overflow: 'hidden', borderWidth: i === 0 ? 2 : 0, borderColor: colors.ink }}>
                <StoredImage file={p} style={{ width: '100%', height: '100%' }} />
                {canEdit ? (
                  <Tap onPress={() => removePhoto(p)} accessibilityLabel={t('removePhoto')} style={{ position: 'absolute', top: 4, end: 4 }}>
                    <View style={{ width: 24, height: 24, borderRadius: 12, backgroundColor: 'rgba(0,0,0,0.55)', alignItems: 'center', justifyContent: 'center' }}>
                      <Icon name="x" size={14} color="#FFFFFF" strokeWidth={2.6} />
                    </View>
                  </Tap>
                ) : null}
              </View>
              {i === 0 ? (
                <AppText variant="caption" align="center">
                  {t('cover')}
                </AppText>
              ) : canEdit ? (
                <Tap onPress={() => makeCover(p)} accessibilityLabel={t('setCover')}>
                  <AppText variant="caption" color="muted" align="center" style={{ textDecorationLine: 'underline' }}>
                    {t('setCover')}
                  </AppText>
                </Tap>
              ) : null}
            </View>
          ))}
        </View>
      )}
      {canEdit ? (
        <Row gap={10} style={{ marginTop: 14 }}>
          <SecondaryButton label={t('addPhotos')} icon="upload" onPress={() => add(false)} style={{ flex: 1 }} />
          <SecondaryButton label={t('takePhoto')} icon="camera" onPress={() => add(true)} style={{ flex: 1 }} />
        </Row>
      ) : null}
      {busy ? (
        <AppText variant="caption" color="muted" style={{ marginTop: 6 }}>
          {t('syncing')}
        </AppText>
      ) : null}
      <FieldError message={error} />
    </View>
  );
}
