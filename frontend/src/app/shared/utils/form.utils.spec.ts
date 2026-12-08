import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import { of } from 'rxjs';
import { createAvailabilityState } from './form.utils';

describe('createAvailabilityState', () => {
  beforeEach(() => {
    vi.useFakeTimers();
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('initializes signals, subjects, countries, and wires debounced availability checks', () => {
    const state = createAvailabilityState();
    const authService = {
      checkUsername: vi.fn().mockReturnValue(of(true)),
      checkEmail: vi.fn().mockReturnValue(of(false)),
      checkPhone: vi.fn().mockReturnValue(of(true)),
    };

    expect(state.usernameTaken()).toBe(false);
    expect(state.emailTaken()).toBe(false);
    expect(state.phoneTaken()).toBe(false);
    expect(state.defaultCountry.code).toBe('+91');

    state.connect(authService, () => state.defaultCountry.code, {
      username: 'alice',
      email: 'alice@example.com',
      phone: '+919999999999',
    });

    // Matching current values resets flags without calling API
    state.usernameSubject.next('alice');
    state.emailSubject.next('alice@example.com');
    state.phoneSubject.next('9999999999');
    vi.advanceTimersByTime(500);
    expect(authService.checkUsername).not.toHaveBeenCalled();
    expect(authService.checkEmail).not.toHaveBeenCalled();
    expect(authService.checkPhone).not.toHaveBeenCalled();

    // Changed values trigger API availability checks after 500ms debounce
    state.usernameSubject.next('bob');
    state.emailSubject.next('bob@example.com');
    state.phoneSubject.next('8888888888');
    vi.advanceTimersByTime(500);

    expect(authService.checkUsername).toHaveBeenCalledWith('bob');
    expect(authService.checkEmail).toHaveBeenCalledWith('bob@example.com');
    expect(authService.checkPhone).toHaveBeenCalledWith('+918888888888');
    expect(state.usernameTaken()).toBe(true);
    expect(state.emailTaken()).toBe(false);
    expect(state.phoneTaken()).toBe(true);

    // destroy() completes subscriptions cleanly
    state.destroy();
    state.usernameSubject.next('charlie');
    vi.advanceTimersByTime(500);
    expect(authService.checkUsername).toHaveBeenCalledTimes(1);
  });
});
