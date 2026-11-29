import AsyncStorage from '@react-native-async-storage/async-storage';
import { createClient, type SupabaseClient } from '@supabase/supabase-js';
import { Platform } from 'react-native';

import { isServerConfigured, SUPABASE_ANON_KEY, SUPABASE_URL } from './config';

if (Platform.OS !== 'web') {
  // supabase-js needs a full URL implementation on phones.
  require('react-native-url-polyfill/auto');
}

let client: SupabaseClient | null = null;

/** The Supabase client, or null when the server isn't configured in this build. */
export function supabase(): SupabaseClient | null {
  if (!isServerConfigured()) return null;
  if (!client) {
    client = createClient(SUPABASE_URL, SUPABASE_ANON_KEY, {
      auth: { storage: AsyncStorage, autoRefreshToken: true, persistSession: true, detectSessionInUrl: false },
    });
  }
  return client;
}
