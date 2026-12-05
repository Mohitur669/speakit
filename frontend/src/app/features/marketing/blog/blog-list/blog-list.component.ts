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
    <div class="min-h-screen bg-primary-50 dark:bg-primary-950 flex flex-col">
      <app-navbar></app-navbar>

      <main class="flex-1 pt-20 pb-16 md:pt-32 md:pb-24">
        <div class="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
          <div class="max-w-3xl mb-16 motion-safe:animate-slide-up">
            <h1
              class="text-4xl sm:text-5xl font-bold text-primary-900 dark:text-white tracking-tight mb-6"
            >
              The
              <span class="text-[#6366F1] dark:text-[#818CF8]">SpeakIT</span>
              Blog
            </h1>
            <p class="text-xl text-primary-600 dark:text-primary-300 leading-relaxed">
              Honest technical breakdowns, architectural decisions, and the lessons learned while
              building SpeakIT.
            </p>
          </div>

          <!-- Featured Article -->
          @if (posts.length > 0) {
            <article class="mb-16 motion-safe:animate-slide-up stagger-1">
              <a
                [routerLink]="['/blog', posts[0].slug]"
                class="group block p-4 sm:p-6 -m-4 sm:-m-6 rounded-3xl hover:bg-white dark:hover:bg-primary-900 border border-transparent hover:border-primary-200 dark:hover:border-primary-700 hover:shadow-md transition-colors"
              >
                <div class="grid md:grid-cols-2 gap-8 items-center">
                  <div
                    class="aspect-[16/9] md:aspect-auto md:h-full w-full rounded-2xl bg-[#6366F1]/10 border border-primary-200 dark:border-primary-700 overflow-hidden flex items-center justify-center"
                  >
                    <svg
                      class="w-20 h-20 text-[#6366F1]/60 dark:text-[#818CF8]/60"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="1.5"
                        d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 01-3-3V5a3 3 0 116 0v6a3 3 0 01-3 3z"
                      ></path>
                    </svg>
                  </div>
                  <div class="py-4">
                    <div class="flex items-center gap-4 text-sm mb-4">
                      <span
                        class="inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#6366F1]/10 text-[#6366F1] dark:text-[#818CF8] font-semibold"
                      >
                        {{ posts[0].category }}
                      </span>
                      <time class="text-primary-500 dark:text-primary-400">{{ posts[0].date }}</time>
                    </div>
                    <h2
                      class="text-3xl font-bold text-primary-900 dark:text-white mb-4 group-hover:text-[#6366F1] dark:group-hover:text-[#818CF8] transition-colors"
                    >
                      {{ posts[0].title }}
                    </h2>
                    <p class="text-lg text-primary-600 dark:text-primary-300 mb-6 line-clamp-3">
                      {{ posts[0].excerpt }}
                    </p>
                    <div class="flex items-center gap-3">
                      <div
                        class="w-10 h-10 rounded-full bg-primary-200 dark:bg-primary-700 overflow-hidden"
                      >
                        <img
                          src="data:image/svg+xml;utf8,<svg xmlns='http://www.w3.org/2000/svg' width='40' height='40'><rect width='40' height='40' fill='%23e2e8f0'/><circle cx='20' cy='15' r='8' fill='%2394a3b8'/><path d='M4 40c0-10 6-16 16-16s16 6 16 16' fill='%2394a3b8'/></svg>"
                          alt="Author"
                          class="w-full h-full object-cover"
                        />
                      </div>
                      <div>
                        <div class="text-sm font-semibold text-primary-900 dark:text-white">
                          {{ posts[0].author }}
                        </div>
                        <div class="text-xs text-primary-500 dark:text-primary-400">{{ posts[0].authorRole }}</div>
                      </div>
                    </div>
                  </div>
                </div>
              </a>
            </article>
          }

          <!-- Article Grid -->
          <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-8 motion-safe:animate-slide-up stagger-2">
            @for (post of posts.slice(1); track post) {
              <article>
                <a [routerLink]="['/blog', post.slug]" class="group block">
                  <div
                    class="aspect-[16/9] w-full rounded-2xl bg-primary-100 dark:bg-primary-800 border border-primary-200 dark:border-primary-700 mb-6 overflow-hidden flex items-center justify-center"
                  >
                    <svg
                      class="w-12 h-12 text-primary-400"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      aria-hidden="true"
                    >
                      <path
                        stroke-linecap="round"
                        stroke-linejoin="round"
                        stroke-width="1.5"
                        d="M10 20l4-16m4 4l4 4-4 4M6 16l-4-4 4-4"
                      ></path>
                    </svg>
                  </div>
                  <div class="flex items-center gap-4 text-sm mb-3">
                    <span [ngClass]="'text-' + post.categoryColor" class="font-semibold">{{
                      post.category
                    }}</span>
                    <time class="text-primary-500 dark:text-primary-400">{{ post.date }}</time>
                  </div>
                  <h3
                    class="text-xl font-bold text-primary-900 dark:text-white mb-3 group-hover:text-[#6366F1] dark:group-hover:text-[#818CF8] transition-colors"
                  >
                    {{ post.title }}
                  </h3>
                  <p class="text-primary-600 dark:text-primary-300 line-clamp-2">
                    {{ post.excerpt }}
                  </p>
                </a>
              </article>
            }
          </div>
        </div>
      </main>

      <app-footer></app-footer>
    </div>
  `,
})
export class BlogListComponent {
  posts = BLOG_POSTS;
}
