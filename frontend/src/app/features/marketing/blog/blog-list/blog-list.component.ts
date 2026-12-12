import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { NavbarComponent } from '../../../../shared/components/navbar/navbar.component';
import { FooterComponent } from '../../../../shared/components/footer/footer.component';
import { BLOG_POSTS } from '../blog.data';

@Component({
  selector: 'app-blog-list',
  standalone: true,
  imports: [CommonModule, RouterLink, NavbarComponent, FooterComponent],
  template: `
    <div class="min-h-screen bg-[var(--m-sheet)] text-[var(--m-ink)] flex flex-col">
      <app-navbar mode="public"></app-navbar>

      <main class="flex-1">
        <!-- Centered Header matching n5JWk.png -->
        <section class="bg-[var(--m-bg)] border-b border-[var(--m-border)] py-12 lg:py-[52px]">
          <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col items-center text-center gap-3">
            <h1 class="font-display text-3xl sm:text-[38px] font-bold text-[var(--m-ink)] tracking-[-0.9px]">
              From Mohitur’s Pen: Engineering Notes
            </h1>
            <p class="text-[16px] leading-[25px] text-[var(--m-muted)] max-w-[760px]">
              Production architecture write-ups and lessons learned while building SpeakIT on session security, rate limiting, latency optimization, webhooks, and container workflows.
            </p>
          </div>
        </section>

        <section class="py-10 lg:pb-14">
          <div class="max-w-[1440px] mx-auto px-4 sm:px-8 lg:px-[72px] flex flex-col gap-5">
            <!-- Dark Featured Article Banner matching n5JWk.png -->
            @if (posts.length > 0) {
              <article>
                <a
                  [routerLink]="['/blog', posts[0].slug]"
                  class="group block p-8 rounded-[8px] bg-[#111318] border border-[#272E3D] hover:border-[#3B82F6] transition-colors flex flex-col gap-3"
                >
                  <div class="text-xs font-semibold text-[#A6ADBB]">
                    Featured Article &bull; {{ posts[0].category }} &bull; {{ posts[0].date }} ({{ posts[0].readTime }})
                  </div>
                  <h2 class="font-display text-[22px] font-bold text-white group-hover:text-[#60A5FA] transition-colors">
                    {{ posts[0].title }}
                  </h2>
                  <p class="text-[14px] leading-[22px] text-[#DCE0E6] max-w-4xl">
                    {{ posts[0].excerpt }}
                  </p>
                  <div class="flex flex-wrap items-center gap-2 pt-1">
                    @for (tag of posts[0].tags.slice(0, 4); track tag) {
                      <span class="px-2.5 py-1 rounded-[4px] bg-[#222938] border border-[#343E52] text-[11.5px] font-semibold text-[#C7D7FE]">
                        {{ tag }}
                      </span>
                    }
                  </div>
                </a>
              </article>
            }

            <!-- 3x2 Clean Article Cards Grid matching n5JWk.png -->
            <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-5">
              @for (post of posts.slice(1); track post) {
                <article class="bg-[var(--m-card)] rounded-[6px] border border-[var(--m-border)] hover:border-[var(--m-border-cobalt)] transition-colors min-h-[268px] p-6 flex flex-col justify-between gap-4">
                  <a [routerLink]="['/blog', post.slug]" class="group flex flex-col flex-1 justify-between gap-4">
                    <div class="flex flex-col gap-1.5">
                      <h3 class="font-display text-[17px] leading-[1.35] font-semibold text-[var(--m-ink)] group-hover:text-[var(--m-cobalt-text)] transition-colors">
                        {{ post.title }}
                      </h3>
                      <div class="text-xs font-medium text-[var(--m-muted)]">
                        <time>{{ post.date }}</time> &bull; {{ post.readTime }}
                      </div>
                      <p class="text-[13.5px] leading-[20px] text-[var(--m-muted)] line-clamp-3 mt-1">
                        {{ post.excerpt }}
                      </p>
                    </div>
                    <div class="flex flex-wrap items-center gap-2">
                      @for (tag of post.tags.slice(0, 3); track tag) {
                        <span class="px-2.5 py-1 rounded-[4px] bg-[var(--m-tint-cobalt)] border border-[var(--m-border)] text-[11.5px] font-semibold text-[var(--m-cobalt-text)]">
                          {{ tag }}
                        </span>
                      }
                    </div>
                  </a>
                </article>
              }
            </div>
          </div>
        </section>
      </main>

      <app-footer></app-footer>
    </div>
  `,
})
export class BlogListComponent {
  posts = BLOG_POSTS;
}
