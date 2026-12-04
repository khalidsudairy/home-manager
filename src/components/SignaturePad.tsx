// Draw a signature with a finger or mouse. Stored as SVG path data on a 300×120 box.
import { useMemo, useRef, useState } from 'react';
import { PanResponder, View, type LayoutChangeEvent } from 'react-native';
import Svg, { Path } from 'react-native-svg';

import { useI18n } from '@/i18n';
import { useTheme } from '@/theme/ThemeProvider';
import { RADIUS } from '@/theme/tokens';
import { AppText, FieldLabel, Row, TextLink } from './ui';

export const SIG_W = 300;
export const SIG_H = 120;

export function SignaturePad({ label, value, onChange }: { label: string; value?: string; onChange: (path: string | undefined) => void }) {
  const { t } = useI18n();
  const { colors } = useTheme();
  const [path, setPath] = useState(value ?? '');
  const size = useRef({ w: SIG_W, h: SIG_H });
  const current = useRef(path);

  const toBox = (x: number, y: number) => {
    const sx = (x / size.current.w) * SIG_W;
    const sy = (y / size.current.h) * SIG_H;
    return `${Math.round(sx * 10) / 10} ${Math.round(sy * 10) / 10}`;
  };

  const responder = useMemo(
    () =>
      PanResponder.create({
        onStartShouldSetPanResponder: () => true,
        onMoveShouldSetPanResponder: () => true,
        onPanResponderTerminationRequest: () => false,
        onPanResponderGrant: (e) => {
          const { locationX, locationY } = e.nativeEvent;
          current.current = `${current.current} M${toBox(locationX, locationY)}`;
          setPath(current.current);
        },
        onPanResponderMove: (e) => {
          const { locationX, locationY } = e.nativeEvent;
          current.current = `${current.current} L${toBox(locationX, locationY)}`;
          setPath(current.current);
        },
        onPanResponderRelease: () => onChange(current.current.trim() || undefined),
      }),
    // eslint-disable-next-line react-hooks/exhaustive-deps
    [],
  );

  const onLayout = (e: LayoutChangeEvent) => {
    size.current = { w: e.nativeEvent.layout.width, h: e.nativeEvent.layout.height };
  };

  return (
    <View>
      <Row style={{ justifyContent: 'space-between' }}>
        <FieldLabel label={label} />
        <TextLink
          label={t('clearSignature')}
          onPress={() => {
            current.current = '';
            setPath('');
            onChange(undefined);
          }}
        />
      </Row>
      <View
        onLayout={onLayout}
        {...responder.panHandlers}
        style={{ height: 140, borderRadius: RADIUS.card, borderWidth: 1, borderColor: colors.lineStrong, backgroundColor: '#FFFFFF', overflow: 'hidden' }}
      >
        <Svg width="100%" height="100%" viewBox={`0 0 ${SIG_W} ${SIG_H}`} preserveAspectRatio="none" pointerEvents="none">
          <Path d={path || 'M0 0'} stroke="#111111" strokeWidth={2.2} fill="none" strokeLinecap="round" strokeLinejoin="round" />
        </Svg>
        {!path ? (
          <View pointerEvents="none" style={{ position: 'absolute', bottom: 10, start: 0, end: 0, alignItems: 'center' }}>
            <AppText variant="caption" style={{ color: '#8A8A8A' }} weight={500}>
              {t('signHere')}
            </AppText>
          </View>
        ) : null}
      </View>
    </View>
  );
}
