export interface SttResult {
  transcript: string;
  language: string;
  duration: number;
  provider: string;
  transliteration?: string;
  mode?: string;
}

export const INDIC_CORE_LANGUAGES: readonly { value: string; label: string }[] = [
  { value: 'hi-IN', label: 'Hindi' },
  { value: 'bn-IN', label: 'Bengali' },
  { value: 'ta-IN', label: 'Tamil' },
  { value: 'te-IN', label: 'Telugu' },
  { value: 'mr-IN', label: 'Marathi' },
  { value: 'kn-IN', label: 'Kannada' },
  { value: 'gu-IN', label: 'Gujarati' },
  { value: 'ml-IN', label: 'Malayalam' },
  { value: 'pa-IN', label: 'Punjabi' },
];
