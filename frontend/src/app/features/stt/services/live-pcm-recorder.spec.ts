import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { downsampleToInt16 } from './live-pcm-recorder';
import { SttService } from './stt.service';
import { environment } from '../../../../environments/environment';

describe('LivePcmRecorder & SttService live translation helpers', () => {
  it('downsamples 48kHz float samples to 16kHz Int16 PCM buffer', () => {
    const input = new Float32Array(48);
    input.fill(0.5);
    const buffer = downsampleToInt16(input, 48000, 16000);
    const view = new Int16Array(buffer);
    expect(view.length).toBe(16);
    expect(view[0]).toBeGreaterThan(16000);
  });

  it('builds ws url with ticket and posts live session payload', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    const stt = TestBed.inject(SttService);
    const httpMock = TestBed.inject(HttpTestingController);

    const wsUrl = stt.buildLiveSttWebSocketUrl('tk-123', 'hi-IN', 'transcribe');
    expect(wsUrl).toContain('/ws/live-stt');
    expect(wsUrl).toContain('ticket=tk-123');
    expect(wsUrl).toContain('language_code=hi-IN');

    stt.saveLiveSession({
      sessionType: 'CONVERSATION',
      title: 'Test',
      language: 'hi-IN,en-IN',
      mode: 'translate',
      durationSeconds: 10,
      transcript: 'Hello',
      characterCount: 5,
    }).subscribe();

    const req = httpMock.expectOne(`${environment.apiUrl}/api/stt/live/session`);
    expect(req.request.method).toBe('POST');
    expect(req.request.body.sessionType).toBe('CONVERSATION');
    req.flush({});
    httpMock.verify();
  });
});
