import { WritableSignal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Observable } from 'rxjs';

/**
 * Manages resend OTP button cooldown timer.
 */
export function runResendCooldown(
  cooldownSignal: WritableSignal<number>,
  getCurrentTimerId: () => ReturnType<typeof setInterval> | undefined,
  setTimerId: (id: ReturnType<typeof setInterval> | undefined) => void
): void {
  cooldownSignal.set(60);
  const currentId = getCurrentTimerId();
  if (currentId) clearInterval(currentId);

  const id = setInterval(() => {
    const val = cooldownSignal() - 1;
    cooldownSignal.set(val);
    if (val <= 0) {
      clearInterval(id);
    }
  }, 1000);
  setTimerId(id);
}

/**
 * Reads optional pre-populated email query parameter from an activated route.
 */
export function extractQueryEmail(route: ActivatedRoute): string {
  return route.snapshot.queryParams['email'] || '';
}

/**
 * Shared subscription helper for OTP verify and resend flows.
 */
export function subscribeOtpAction<T>(
  request$: Observable<T>,
  busySignal: WritableSignal<boolean>,
  errorSignal: WritableSignal<string>,
  fallbackError: string,
  onSuccess: (res: T) => void
): void {
  busySignal.set(true);
  errorSignal.set('');
  request$.subscribe({
    next: (res) => {
      busySignal.set(false);
      onSuccess(res);
    },
    error: (err) => {
      errorSignal.set(err?.error?.message || fallbackError);
      busySignal.set(false);
    }
  });
}
