// Look at a document: details, the photo itself, or open the PDF.
import { Redirect, useLocalSearchParams, useRouter } from 'expo-router';
import { useState } from 'react';
import { View } from 'react-native';

import { DeleteButton, KeyValue } from '@/components/more-ui';
import { Sheet } from '@/components/Sheet';
import { StoredImage } from '@/components/StoredImage';
import { AppText, Note, PrimaryButton } from '@/components/ui';
import { useStore } from '@/data/store';
import { useI18n } from '@/i18n';
import { isEmbeddedPreview } from '@/lib/env';
import { openStoredFile } from '@/lib/openFile';
import { deleteFile } from '@/sync/files';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';

export default function DocumentView() {
  const { id } = useLocalSearchParams<{ id: string }>();
  const { t, date } = useI18n();
  const { colors } = useTheme();
  const router = useRouter();
  const doc = useStore((s) => s.documents.find((d) => d.id === id));
  const remove = useStore((s) => s.remove);
  const [failed, setFailed] = useState(false);
  if (!doc) return <Redirect href="/" />;
  const hasFile = !!(doc.path || doc.dataUrl);
  const isImage = (doc.mime ?? '').startsWith('image/');

  return (
    <Sheet
      title={doc.name}
      footer={hasFile && !isEmbeddedPreview() ? <PrimaryButton label={t('openFile')} icon="eye" onPress={async () => setFailed(!(await openStoredFile(doc)))} /> : undefined}
    >
      <View>
        <KeyValue label={t('documentType')} value={t(`doc_${doc.type}`)} />
        <KeyValue label={t('date')} value={date(doc.addedOn)} />
        {doc.expiry ? <KeyValue label={t('expiry')} value={date(doc.expiry)} /> : null}
        {doc.fileName ? <KeyValue label={t('file')} value={doc.fileName} /> : null}
        {doc.pages ? <KeyValue label={t('pagesCount', { n: doc.pages })} value="" /> : null}
      </View>
      {hasFile && isImage ? (
        <View style={{ borderRadius: RADIUS.card, overflow: 'hidden', borderWidth: 1, borderColor: colors.line }}>
          <StoredImage file={doc} contain style={{ width: '100%', height: 420, backgroundColor: colors.soft }} />
        </View>
      ) : null}
      {!hasFile ? (
        <AppText variant="sub" color="muted">
          {t('noFileAttached')}
        </AppText>
      ) : null}
      {failed ? <Note tone="warning">{t('uploadFailed', { message: '' })}</Note> : null}
      <DeleteButton
        onDelete={async () => {
          await deleteFile(doc);
          remove('documents', doc.id, doc.name);
          router.back();
        }}
      />
    </Sheet>
  );
}
