/**
 * User login page component handling authentication
 * form submission and redirect to TTS on success.
 */
import { Component, inject, signal, OnInit } from '@angular/core';

import { FormsModule } from '@angular/forms';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { AuthService } from '../../../core/auth/auth.service';
import { NavbarComponent } from '../../../shared/components/navbar/navbar.component';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule, RouterLink, NavbarComponent],
  template: `
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950">
      <app-navbar></app-navbar>

      <div class="flex items-center justify-center px-4 py-16">
        <div class="w-full max-w-md motion-safe:animate-fade-in">
          <div
            class="bg-white dark:bg-primary-900 rounded-2xl border border-primary-200 dark:border-primary-700 shadow-xl overflow-hidden"
          >
            <div class="p-8 pb-0">
              <h1 class="text-2xl font-bold text-primary-900 dark:text-white mb-2">Sign in to SpeakIT</h1>
              <p class="text-primary-600 dark:text-primary-400">Enter your credentials to access your voice workspace</p>
            </div>

            <div class="p-8">
              <form (submit)="onSubmit()" class="space-y-6">
                <div>
                  <label
                    for="login-identifier"
                    class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2"
                    >Phone, email or username</label
                  >
                  <input
                    id="login-identifier"
                    [(ngModel)]="username"
                    (input)="username = username.toLowerCase()"
                    name="username"
                    type="text"
                    autocomplete="username"
                    required
                    placeholder="Enter your phone, email or username"
                    class="w-full min-h-[44px] px-4 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors lowercase"
                  />
                </div>

                <div>
                  <label
                    for="login-password"
                    class="block text-sm font-medium text-primary-700 dark:text-primary-300 mb-2"
                    >Password</label
                  >
                  <div class="relative">
                    <input
                      id="login-password"
                      [(ngModel)]="password"
                      name="password"
                      [type]="showPassword() ? 'text' : 'password'"
                      autocomplete="current-password"
                      required
                      placeholder="••••••••"
                      class="w-full min-h-[44px] pl-4 pr-12 py-3 rounded-xl bg-primary-50 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 text-primary-900 dark:text-white placeholder-primary-400 focus:outline-none focus:ring-2 focus:ring-[#6366F1]/50 focus:border-[#6366F1] transition-colors"
                    />
                    <button
                      type="button"
                      (click)="togglePassword()"
                      [attr.aria-label]="showPassword() ? 'Hide password' : 'Show password'"
                      class="absolute right-1 top-1/2 -translate-y-1/2 min-w-[44px] min-h-[44px] flex items-center justify-center text-primary-400 hover:text-primary-600 dark:hover:text-primary-300 transition-colors"
                    >
                      @if (!showPassword()) {
                        <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M15 12a3 3 0 11-6 0 3 3 0 016 0z"
                          ></path>
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M2.458 12C3.732 7.943 7.523 5 12 5c4.478 0 8.268 2.943 9.542 7-1.274 4.057-5.064 7-9.542 7-4.477 0-8.268-2.943-9.542-7z"
                          ></path>
                        </svg>
                      }
                      @if (showPassword()) {
                        <svg class="w-5 h-5" fill="none" stroke="currentColor" viewBox="0 0 24 24">
                          <path
                            stroke-linecap="round"
                            stroke-linejoin="round"
                            stroke-width="2"
                            d="M13.875 18.825A10.05 10.05 0 0112 19c-4.478 0-8.268-2.943-9.542-7a9.97 9.97 0 011.563-3.04m4.533-4.533A9.93 9.93 0 0112 5c4.478 0 8.268 2.943 9.542 7a10.025 10.025 0 01-4.132 5.411m0 0L21 21m-2.122-2.122L3 3m5.303 5.303a3 3 0 104.243 4.243"
                          ></path>
                        </svg>
                      }
                    </button>
                  </div>
                  <div class="flex justify-end mt-2">
                    <a
                      routerLink="/forgot-password"
                      class="inline-flex items-center min-h-[36px] px-1 text-xs font-semibold text-[#6366F1] dark:text-indigo-400 hover:underline transition-colors"
                      >Forgot password?</a
                    >
                  </div>
                </div>

                @if (error()) {
                  <div
                    role="alert"
                    class="p-4 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800/30"
                  >
                    <p class="text-sm text-red-600 dark:text-red-400 flex items-center gap-2">
                      <svg
                        class="w-4 h-4 shrink-0"
                        fill="none"
                        stroke="currentColor"
                        viewBox="0 0 24 24"
                      >
                        <path
                          stroke-linecap="round"
                          stroke-linejoin="round"
                          stroke-width="2"
                          d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z"
                        ></path>
                      </svg>
                      {{ error() }}
                    </p>
                  </div>
                }

                <button
                  type="submit"
                  [disabled]="loading()"
                  class="w-full min-h-[44px] py-3 px-6 rounded-xl font-semibold text-white bg-[#6366F1] hover:bg-[#4F46E5] disabled:opacity-50 disabled:cursor-not-allowed transition-colors shadow-sm active:scale-[0.98] flex items-center justify-center gap-2"
                >
                  @if (loading()) {
                    <svg class="w-5 h-5 animate-spin" fill="none" viewBox="0 0 24 24">
                      <circle
                        class="opacity-25"
                        cx="12"
                        cy="12"
                        r="10"
                        stroke="currentColor"
                        stroke-width="4"
                      ></circle>
                      <path
                        class="opacity-75"
                        fill="currentColor"
                        d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4z"
                      ></path>
                    </svg>
                  }
                  {{ loading() ? 'Signing in...' : 'Sign in' }}
                </button>
              </form>

              <div class="relative my-8">
                <div class="absolute inset-0 flex items-center">
                  <div class="w-full border-t border-primary-200 dark:border-primary-700"></div>
                </div>
                <div class="relative flex justify-center">
                  <span class="px-4 text-sm text-primary-500 bg-white dark:bg-primary-900">or</span>
                </div>
              </div>

              <p class="text-center text-primary-600 dark:text-primary-400">
                Don't have an account?
                <a
                  [routerLink]="['/signup']"
                  [queryParams]="pendingRedirect ? { redirect: pendingRedirect } : {}"
                  class="font-semibold text-[#6366F1] dark:text-indigo-400 hover:underline transition-colors"
                  >Create one</a
                >
              </p>
            </div>
          </div>

          <p class="text-center text-sm text-primary-500 mt-6">
            By signing in, you agree to our
            <a routerLink="/terms" class="text-[#6366F1] dark:text-indigo-400 hover:underline">Terms of Service</a>
            and
            <a routerLink="/privacy" class="text-[#6366F1] dark:text-indigo-400 hover:underline">Privacy Policy</a>.
          </p>
        </div>
      </div>
    </div>
  `,
})
export class LoginComponent implements OnInit {
  username = '';
  password = '';
  showPassword = signal(false);
  loading = signal(false);
  error = signal('');
  pendingRedirect = '';

  private authService = inject(AuthService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  ngOnInit(): void {
    this.pendingRedirect = this.route.snapshot.queryParams['redirect'] || '';
    if (this.authService.isLoggedIn()) {
      if (this.pendingRedirect) {
        this.router.navigateByUrl(this.pendingRedirect);
      } else {
        this.router.navigate(['/tts']);
      }
      return;
    }
  }

  togglePassword(): void {
    this.showPassword.update((v) => !v);
  }

  onSubmit(): void {
    this.loading.set(true);
    this.error.set('');
    this.authService.login({ username: this.username, password: this.password }).subscribe({
      next: () => {
        if (this.pendingRedirect) {
          this.router.navigateByUrl(this.pendingRedirect);
        } else {
          this.router.navigate(['/tts']);
        }
      },
      error: (err: any) => {
        if (err.status === 403 && err.error?.error === 'EMAIL_NOT_VERIFIED') {
          const emailGuess = err.error?.message || (this.username.includes('@') ? this.username : '');
          this.router.navigate(['/verify-email'], { queryParams: { email: emailGuess, username: this.username } });
        } else {
          this.error.set('Invalid credentials. Please check your identifier and password.');
        }
        this.loading.set(false);
      },
    });
  }
}
