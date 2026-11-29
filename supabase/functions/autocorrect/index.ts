// Fixes spelling in short Arabic or English text (shopping items, notes, problem reports).
// Uses Claude Haiku 5.5, the small low-cost model the owner asked for. Without ANTHROPIC_API_KEY set
// (supabase secrets set ANTHROPIC_API_KEY=...), it returns the text unchanged.
// Deploy: supabase functions deploy autocorrect
import Anthropic from 'npm:@anthropic-ai/sdk';
import { zodOutputFormat } from 'npm:@anthropic-ai/sdk/helpers/zod';
import { createClient } from 'jsr:@supabase/supabase-js@2';
import { z } from 'npm:zod';

import { corsHeaders, json } from '../_shared/cors.ts';

const Result = z.object({
  text: z.string(),
  matched: z.string().nullable(),
});

const SYSTEM = `You fix spelling in short text typed by household staff in Saudi Arabia, in Arabic or English (sometimes mixed).
Rules:
- Fix spelling and obvious typos only. Keep the meaning, the language and the script the person used. Never translate.
- Keep numbers, quantities, units, brand names and people's names exactly as written.
- If the text means the same thing as one of the known names provided, return that known name exactly in "matched"; otherwise null.
- If nothing needs fixing, return the text unchanged.`;

Deno.serve(async (req) => {
  if (req.method === 'OPTIONS') return new Response('ok', { headers: corsHeaders });
  if (req.method !== 'POST') return json({ error: 'Use POST' }, 405);

  // Only signed-in household members may use it.
  const supabase = createClient(Deno.env.get('SUPABASE_URL')!, Deno.env.get('SUPABASE_ANON_KEY')!, {
    global: { headers: { Authorization: req.headers.get('Authorization') ?? '' } },
  });
  const { data } = await supabase.auth.getUser();
  if (!data?.user) return json({ error: 'Not signed in' }, 401);

  let body: { text?: string; known?: string[] };
  try {
    body = await req.json();
  } catch {
    return json({ error: 'Invalid JSON' }, 400);
  }
  const text = (body.text ?? '').slice(0, 500);
  if (!text.trim()) return json({ text, matched: null, changed: false });

  const apiKey = Deno.env.get('ANTHROPIC_API_KEY');
  if (!apiKey) return json({ text, matched: null, changed: false, reason: 'no_api_key' });

  try {
    const client = new Anthropic({ apiKey });
    const known = (body.known ?? []).slice(0, 200).map((k) => `- ${k}`).join('\n');
    const response = await client.messages.parse({
      model: 'claude-haiku-5-5',
      max_tokens: 1024,
      system: SYSTEM,
      output_config: { effort: 'low', format: zodOutputFormat(Result) },
      messages: [{ role: 'user', content: `Known names:\n${known || '(none)'}\n\nText:\n${text}` }],
    });
    if (response.stop_reason === 'refusal' || !response.parsed_output) {
      return json({ text, matched: null, changed: false });
    }
    const fixed = response.parsed_output.text.trim() || text;
    return json({ text: fixed, matched: response.parsed_output.matched, changed: fixed !== text });
  } catch (e) {
    // Never block saving because of the AI: fall back to the original text.
    return json({ text, matched: null, changed: false, reason: e instanceof Error ? e.message : 'error' });
  }
});
