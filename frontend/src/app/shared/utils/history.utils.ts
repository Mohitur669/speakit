import { WritableSignal } from '@angular/core';
import { Observable } from 'rxjs';

interface PagedResponse<T> {
  content?: T[];
  page: {
    totalPages: number;
    totalElements: number;
  };
}

/**
 * Shared loader for paginated user history tables (TTS/STT & billing history).
 */
export function loadPagedHistory<T>(
  request$: Observable<PagedResponse<T>>,
  signals: {
    items: WritableSignal<T[]>;
    totalPages: WritableSignal<number>;
    totalElements: WritableSignal<number>;
    loading: WritableSignal<boolean>;
  },
  onError: () => void
): void {
  signals.loading.set(true);
  request$.subscribe({
    next: (res) => {
      signals.items.set(res.content || []);
      signals.totalPages.set(res.page.totalPages);
      signals.totalElements.set(res.page.totalElements);
      signals.loading.set(false);
    },
    error: () => {
      onError();
      signals.loading.set(false);
    }
  });
}
