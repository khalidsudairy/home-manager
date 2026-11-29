import { useMemo } from 'react';

import { useStore } from '@/data/store';
import { monthKeyOf, parseISODate, type ISODate, type MonthKey } from '@/lib/dates';
import { ar as arBase, en as enBase } from './strings';
import { arMore, enMore } from './strings-more';

export type Lang = 'en' | 'ar';

const en = { ...enBase, ...enMore };
const ar = { ...arBase, ...arMore };
export type StringKey = keyof typeof en;

type PluralBase<K extends string> = K extends `${infer B}_one` ? B : never;
export type PluralKey = PluralBase<StringKey>;

const TABLES: Record<Lang, Record<StringKey, string>> = { en, ar };

// Saudi locale defaults to the Islamic calendar and Arabic-Indic digits; force Gregorian dates and Latin digits.
const LOCALE: Record<Lang, string> = { en: 'en-GB', ar: 'ar-SA-u-ca-gregory-nu-latn' };
const NUMBER_LOCALE: Record<Lang, string> = { en: 'en-US', ar: 'en-US' };

function pluralCategory(lang: Lang, n: number): 'one' | 'two' | 'few' | 'many' | 'other' {
  if (lang === 'ar') {
    if (n === 1) return 'one';
    if (n === 2) return 'two';
    const mod100 = n % 100;
    if (mod100 >= 3 && mod100 <= 10) return 'few';
    if (mod100 >= 11 && mod100 <= 99) return 'many';
    return 'other';
  }
  return n === 1 ? 'one' : 'other';
}

function fill(template: string, vars?: Record<string, string | number>) {
  if (!vars) return template;
  return template.replace(/\{(\w+)\}/g, (_, k: string) => (vars[k] === undefined ? `{${k}}` : String(vars[k])));
}

function safeFormat(fn: () => string, fallback: string) {
  try {
    return fn();
  } catch {
    return fallback;
  }
}

export function makeI18n(lang: Lang) {
  const table = TABLES[lang];
  const locale = LOCALE[lang];

  const t = (key: StringKey, vars?: Record<string, string | number>) => fill(table[key] ?? en[key] ?? key, vars);

  const plural = (base: PluralKey, n: number, vars?: Record<string, string | number>) =>
    fill(table[`${base}_${pluralCategory(lang, n)}` as StringKey] ?? table[`${base}_other` as StringKey], { n, ...vars });

  const number = (n: number) =>
    safeFormat(() => new Intl.NumberFormat(NUMBER_LOCALE[lang], { maximumFractionDigits: 0 }).format(n), String(Math.round(n)));

  const money = (n: number) => `${number(n)} ${table.sar}`;

  const date = (iso: ISODate) =>
    safeFormat(
      () => new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'short', year: 'numeric' }).format(parseISODate(iso)),
      iso,
    );

  const dayMonth = (iso: ISODate) =>
    safeFormat(() => new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'short' }).format(parseISODate(iso)), iso);

  const month = (key: MonthKey, style: 'long' | 'short' = 'long', withYear = true) =>
    safeFormat(
      () =>
        new Intl.DateTimeFormat(locale, withYear ? { month: style, year: 'numeric' } : { month: style }).format(
          parseISODate(`${key}-01`),
        ),
      key,
    );

  const hijri = (iso: ISODate) => {
    try {
      const out = new Intl.DateTimeFormat(lang === 'ar' ? 'ar-SA-u-ca-islamic-umalqura-nu-latn' : 'en-u-ca-islamic-umalqura', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
      }).format(parseISODate(iso));
      return out;
    } catch {
      return null;
    }
  };

  const duration = ({ years, months }: { years: number; months: number }) => {
    if (years === 0 && months === 0) return table.lessThanAMonth;
    const y = years > 0 ? plural('years', years) : '';
    const m = months > 0 ? plural('months', months) : '';
    if (y && m) return t('durationJoin', { a: y, b: m });
    return y || m;
  };

  const percent = (fraction: number) => `${fraction >= 0 ? '+' : '−'}${Math.round(Math.abs(fraction) * 100)}%`;

  return {
    lang,
    isRTL: lang === 'ar',
    t,
    plural,
    number,
    money,
    date,
    dayMonth,
    month,
    monthOf: (iso: ISODate, style: 'long' | 'short' = 'long') => month(monthKeyOf(iso), style),
    hijri,
    duration,
    percent,
  };
}

export type I18n = ReturnType<typeof makeI18n>;

export function useI18n(): I18n {
  const lang = useStore((s) => s.settings.lang);
  return useMemo(() => makeI18n(lang), [lang]);
}
