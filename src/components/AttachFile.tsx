import { View } from 'react-native';

import { useI18n } from '@/i18n';
import { pickFiles, type PickedFile } from '@/lib/pickFiles';
import { Icon } from './Icon';
import { AppText, FieldLabel, Row, SecondaryButton, TextLink } from './ui';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';

/** Attach one photo or PDF to a form. Shows what is attached, with a way to remove it. */
export function AttachFile({ value, onChange }: { value?: PickedFile; onChange: (f: PickedFile | undefined) => void }) {
  const { t } = useI18n();
  const { colors } = useTheme();
  return (
    <View>
      <FieldLabel label={t('file')} />
      {value ? (
        <Row gap={12} style={{ borderWidth: 1, borderColor: colors.lineStrong, borderRadius: RADIUS.card, padding: 12 }}>
          <Icon name={value.mime.startsWith('image/') ? 'camera' : 'doc'} size={22} color={colors.ink} />
          <View style={{ flex: 1, minWidth: 0 }}>
            <AppText variant="subStrong" numberOfLines={1}>
              {value.name}
            </AppText>
            <AppText variant="caption" color="muted" weight={400}>
              {t('fileSize', { n: Math.max(1, Math.round(value.size / 1024)) })}
            </AppText>
          </View>
          <TextLink label={t('delete')} onPress={() => onChange(undefined)} />
        </Row>
      ) : (
        <SecondaryButton
          label={t('attachFile')}
          icon="upload"
          onPress={async () => {
            const [f] = await pickFiles({ multiple: false });
            if (f) onChange(f);
          }}
        />
      )}
    </View>
  );
}
