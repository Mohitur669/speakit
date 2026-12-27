import { Component, OnInit, inject, signal } from '@angular/core';

import { RouterLink, ActivatedRoute } from '@angular/router';
import { NavbarComponent } from '../../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../../shared/components/footer/footer.component';
import { ToastService } from '../../../../core/services/toast.service';
import { BLOG_POSTS, BlogPost } from '../blog.data';

@Component({
  selector: 'app-blog-detail',
  standalone: true,
  imports: [RouterLink, NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-bg)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <main class="flex-1 py-12 lg:py-14">
        @if (post) {
          <article class="max-w-[760px] mx-auto px-4 sm:px-6 flex flex-col gap-6">
            <a
              routerLink="/blog"
              class="inline-flex items-center gap-1.5 text-[13px] font-semibold text-[var(--m-cobalt-text)] hover:underline w-fit"
            >
              Back to Engineering Blogs
            </a>
            <h1 class="font-display text-3xl sm:text-[38px] font-bold text-[var(--m-ink)] tracking-[-1px] leading-[1.15]">
              {{ post.title }}
            </h1>
            <div class="text-[14px] font-medium text-[var(--m-muted)] pb-6 border-b border-[var(--m-border)]">
              By {{ post.author }} &bull; {{ post.date }} &bull; {{ post.readTime }} &bull; {{ post.category }}
            </div>
            <div
              class="prose max-w-none text-[16px] leading-[26px] text-[var(--m-ink)] space-y-5"
              [innerHTML]="post.content"
            ></div>
            <!-- Share / Tags -->
            <div
              class="mt-6 pt-6 border-t border-[var(--m-border)] flex flex-col sm:flex-row sm:items-center justify-between gap-4"
            >
              <div class="flex flex-wrap gap-2">
                @for (tag of post.tags; track tag) {
                  <span
                    class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border)] text-[var(--m-cobalt-text)] text-xs font-semibold"
                    >{{ tag }}</span
                  >
                }
              </div>
              <div class="flex items-center gap-3">
                <span class="text-sm font-medium text-[var(--m-muted)]">Share article</span>
                <button
                  type="button"
                  (click)="copyArticleLink()"
                  [attr.aria-label]="linkCopied() ? 'Link copied' : 'Copy article link'"
                  class="min-w-[40px] min-h-[40px] rounded-[6px] bg-[var(--m-control)] border border-[var(--m-border)] flex items-center justify-center text-[var(--m-muted)] hover:bg-[var(--m-cobalt)] hover:text-white hover:border-[var(--m-cobalt)] transition-colors"
                >
                  @if (linkCopied()) {
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                      <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2.5" d="M5 13l4 4L19 7"></path>
                    </svg>
                  } @else {
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24" aria-hidden="true">
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="2"
                        d="M13.828 10.172a4 4 0 00-5.656 0l-4 4a4 4 0 105.656 5.656l1.102-1.101m-.758-4.899a4 4 0 005.656 0l4-4a4 4 0 00-5.656-5.656l-1.1 1.1"
                      ></path>
                    </svg>
                  }
                </button>
              </div>
            </div>
          </article>
        }

        @if (!post) {
          <div class="max-w-[760px] mx-auto px-4 text-center py-20">
            <h2 class="font-display text-2xl font-bold text-[var(--m-ink)]">Article not found</h2>
            <a routerLink="/blog" class="text-[var(--m-cobalt-text)] mt-4 inline-flex items-center min-h-[44px] hover:underline"
              >Return to blog</a
            >
          </div>
        }
      </main>

      <app-footer></app-footer>
    </div>
  `,
  styles: [
    `
      /* Article typography and code blocks */
      ::ng-deep .prose h2,
      ::ng-deep .prose h3 {
        font-family: var(--font-display);
        color: var(--m-ink);
        font-weight: 700;
        margin-top: 2rem;
        margin-bottom: 0.75rem;
      }
      ::ng-deep .prose pre {
        background-color: #111318 !important;
        color: #F3F5F9 !important;
        border: 1px solid #272E3D;
        border-radius: 6px;
        padding: 1.25rem;
        overflow-x: auto;
        font-size: 0.875em;
      }
      ::ng-deep .prose code {
        color: var(--m-cobalt-text);
        background-color: var(--m-tint-cobalt);
        padding: 0.125rem 0.3rem;
        border-radius: 4px;
        font-weight: 600;
      }
      ::ng-deep .prose pre code {
        color: inherit;
        background-color: transparent;
        padding: 0;
        font-weight: 400;
      }
    `,
  ],
})
export class BlogDetailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private toast = inject(ToastService);

  post: BlogPost | undefined;
  linkCopied = signal(false);

  ngOnInit() {
    this.route.paramMap.subscribe((params) => {
      const slug = params.get('slug');
      this.post = BLOG_POSTS.find((p) => p.slug === slug);
    });
  }

  copyArticleLink() {
    if (typeof window === 'undefined' || !navigator.clipboard) return;
    navigator.clipboard
      .writeText(window.location.href)
      .then(() => {
        this.linkCopied.set(true);
        this.toast.success('Article link copied to clipboard');
        setTimeout(() => this.linkCopied.set(false), 2000);
      })
      .catch(() => {
        this.toast.error('Could not copy link');
      });
  }
}
