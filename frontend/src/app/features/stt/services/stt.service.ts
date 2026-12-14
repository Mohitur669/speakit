import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../../environments/environment';
import { SttResult } from '../models/stt.models';

export interface LiveSessionTurnPayload {
  speaker: string;
  sourceLanguage: string;
  targetLanguage: string;
  originalText: string;
  translatedText?: string;
}

export interface SaveLiveSessionPayload {
  id?: string;
  sessionId?: string;
  sessionType: 'CONVERSATION' | 'SOLO';
  title: string;
  language: string;
  mode: string;
  durationSeconds: number;
  transcript: string;
  characterCount: number;
  turns?: LiveSessionTurnPayload[];
}

@Injectable({
  providedIn: 'root'
})
export class SttService {
  private http = inject(HttpClient);
  private apiUrl = `${environment.apiUrl}/api/stt`;

  /**
   * Transcribes an audio file using the backend API.
   * @param file The audio file to transcribe.
   * @param language Optional language code.
   * @param provider Optional preferred provider engine.
   * @param mode Optional processing mode ('transcribe', 'translate', 'codemix', 'translit').
   */
  transcribe(file: File, language?: string, provider?: string, mode?: string): Observable<SttResult> {
    return this.postTranscription('transcribe', file, undefined, language, provider, mode);
  }

  /**
   * Transcribes a recorded live voice audio blob.
   * @param blob The recorded audio blob.
   * @param language Optional language code.
   * @param provider Optional preferred provider.
   * @param mode Optional processing mode ('transcribe', 'translate', 'codemix', 'translit').
   */
  transcribeLive(blob: Blob, language?: string, provider?: string, mode?: string): Observable<SttResult> {
    const filename = blob.type.includes('mp4') ? 'audio.m4a' : 'audio.webm';
    return this.postTranscription('transcribe-live', blob, filename, language, provider, mode);
  }

  private postTranscription(
    endpoint: string,
    payload: Blob,
    filename?: string,
    language?: string,
    provider?: string,
    mode?: string
  ): Observable<SttResult> {
    const formData = new FormData();
    if (filename) {
      formData.append('file', payload, filename);
    } else {
      formData.append('file', payload);
    }
    if (language) {
      formData.append('language', language);
    }
    if (provider) {
      formData.append('provider', provider);
    }
    if (mode) {
      formData.append('mode', mode);
    }
    return this.http.post<SttResult>(`${this.apiUrl}/${endpoint}`, formData);
  }

  /**
   * Translates text to a target language.
   */
  translate(text: string, sourceLanguage: string, targetLanguage: string, mode?: string): Observable<{ translatedText: string; sourceLanguage: string }> {
    return this.http.post<{ translatedText: string; sourceLanguage: string }>(`${this.apiUrl}/translate`, {
      text,
      sourceLanguage,
      targetLanguage,
      mode
    });
  }

  /**
   * Transliterates text across scripts.
   */
  transliterate(text: string, sourceLanguage?: string, targetLanguage?: string): Observable<{ transliteratedText: string; sourceLanguage: string; targetLanguage: string }> {
    return this.http.post<{ transliteratedText: string; sourceLanguage: string; targetLanguage: string }>(`${this.apiUrl}/transliterate`, {
      text,
      sourceLanguage,
      targetLanguage
    });
  }

  /**
   * Persists a live transcription or two-speaker translation session to history.
   */
  saveLiveSession(payload: SaveLiveSessionPayload): Observable<unknown> {
    return this.http.post(`${this.apiUrl}/live/session`, payload);
  }

  /**
   * Builds the authenticated WebSocket URL for real-time PCM streaming (/ws/live-stt).
   */
  buildLiveSttWebSocketUrl(ticket: string, languageCode: string, mode = 'transcribe'): string {
    const base = environment.apiUrl.replace(/^http/i, 'ws').replace(/\/$/, '');
    const params = new URLSearchParams({
      ticket,
      language_code: languageCode,
      mode,
    });
    return `${base}/ws/live-stt?${params.toString()}`;
  }
}
