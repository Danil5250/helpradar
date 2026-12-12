<template>
  <div class="mx-auto w-full max-w-[1440px] pt-4 md:pt-8">
    <section
      class="relative overflow-hidden rounded-[2rem] bg-forest px-6 py-12 text-almost-white md:px-12 md:py-16 lg:grid lg:min-h-[540px] lg:grid-cols-[1.1fr_0.9fr] lg:items-center lg:gap-10 lg:px-16"
      aria-labelledby="how-title"
    >
      <div class="relative z-10 max-w-2xl">
        <p class="mb-5 inline-flex items-center gap-2 rounded-full border border-almost-white/40 px-4 py-2 text-xs font-bold uppercase tracking-[0.16em]">
          <span class="h-2 w-2 rounded-full bg-radar" aria-hidden="true" />{{ t('how.eyebrow') }}
        </p>
        <h1 id="how-title" class="font-kharkiv text-4xl leading-[1.08] sm:text-5xl xl:text-6xl">{{ t('how.title') }}</h1>
        <p class="mt-6 max-w-xl text-lg leading-relaxed text-almost-white/85 md:text-xl">{{ t('how.intro') }}</p>
        <div class="mt-8 flex flex-col gap-3 sm:flex-row sm:flex-wrap">
          <AppButton to="/main" size="lg" block class="sm:w-auto">{{ t('how.browse') }}<span aria-hidden="true">↗</span></AppButton>
          <AppButton href="#how-steps" variant="inverse" size="lg" block class="sm:w-auto">{{ t('how.see_steps') }}</AppButton>
        </div>
      </div>

      <div class="relative mx-auto mt-12 aspect-square w-full max-w-[430px] lg:mt-0" aria-hidden="true">
        <div class="radar-face absolute inset-[3%] rounded-full border border-almost-white/35" />
        <div class="absolute inset-[17%] rounded-full border border-almost-white/30" />
        <div class="absolute inset-[31%] rounded-full border border-almost-white/30" />
        <div class="absolute inset-[45%] rounded-full border border-almost-white/40" />
        <div class="absolute left-1/2 top-[3%] h-[94%] w-px bg-almost-white/15" />
        <div class="absolute left-[3%] top-1/2 h-px w-[94%] bg-almost-white/15" />
        <svg viewBox="0 0 430 430" class="absolute inset-0 h-full w-full" fill="none">
          <path
            d="M95 293 C142 307 138 205 206 218 C268 233 263 123 337 140"
            stroke="#FF8C00"
            stroke-width="5"
            stroke-linecap="round"
            stroke-dasharray="1 11"
          />
          <circle cx="95" cy="293" r="10" fill="#FF8C00" stroke="white" stroke-width="4" />
          <circle cx="337" cy="140" r="10" fill="#FF8C00" stroke="white" stroke-width="4" />
        </svg>
        <span class="absolute left-[4%] top-[70%] rounded-xl bg-almost-white px-3 py-2 text-sm font-bold text-charcoal shadow-lg">{{
          t('how.radar_you')
        }}</span>
        <span class="absolute right-[-1%] top-[17%] rounded-xl bg-almost-white px-3 py-2 text-sm font-bold text-charcoal shadow-lg">{{
          t('how.radar_help')
        }}</span>
        <span
          class="absolute left-[38%] top-[45%] grid h-12 w-12 place-items-center rounded-full bg-radar text-charcoal shadow-[0_0_0_10px_rgba(255,140,0,0.16)]"
          ><AppIcon name="check" class="h-6 w-6"
        /></span>
      </div>
    </section>

    <section class="py-16 md:py-24" aria-labelledby="how-roles-title">
      <div class="max-w-3xl">
        <p class="text-sm font-bold uppercase tracking-[0.16em] text-forest">{{ t('how.roles_eyebrow') }}</p>
        <h2 id="how-roles-title" class="mt-3 font-kharkiv text-3xl leading-tight md:text-4xl">{{ t('how.roles_title') }}</h2>
        <p class="mt-4 text-lg leading-relaxed text-sage">{{ t('how.roles_intro') }}</p>
      </div>
      <div class="mt-8 grid gap-5 lg:grid-cols-2">
        <article class="flex flex-col rounded-[2rem] bg-almost-white p-7 shadow-sm md:p-9">
          <div class="mb-6 flex h-14 w-14 items-center justify-center rounded-2xl bg-sand text-forest"><AppIcon name="user" class="h-7 w-7" /></div>
          <p class="text-xs font-bold uppercase tracking-[0.15em] text-sage">{{ t('how.recipient_label') }}</p>
          <h3 class="mt-2 font-kharkiv text-2xl md:text-3xl">{{ t('how.recipient_title') }}</h3>
          <p class="mt-4 flex-1 leading-relaxed text-sage">{{ t('how.recipient_text') }}</p>
          <NuxtLink
            to="/main"
            class="mt-7 inline-flex min-h-11 items-center gap-2 self-start font-bold text-forest underline decoration-radar decoration-2 underline-offset-4 hover:text-forest-dark"
            >{{ t('how.recipient_link') }}<span aria-hidden="true">↗</span></NuxtLink
          >
        </article>
        <article class="flex flex-col rounded-[2rem] bg-almost-white p-7 shadow-sm md:p-9">
          <div class="mb-6 flex h-14 w-14 items-center justify-center rounded-2xl bg-sand text-forest"><AppIcon name="check-circle" class="h-7 w-7" /></div>
          <p class="text-xs font-bold uppercase tracking-[0.15em] text-sage">{{ t('how.volunteer_label') }}</p>
          <h3 class="mt-2 font-kharkiv text-2xl md:text-3xl">{{ t('how.volunteer_title') }}</h3>
          <p class="mt-4 flex-1 leading-relaxed text-sage">{{ t('how.volunteer_text') }}</p>
          <NuxtLink
            to="/main"
            class="mt-7 inline-flex min-h-11 items-center gap-2 self-start font-bold text-forest underline decoration-radar decoration-2 underline-offset-4 hover:text-forest-dark"
            >{{ t('how.volunteer_link') }}<span aria-hidden="true">↗</span></NuxtLink
          >
        </article>
      </div>
    </section>

    <section id="how-steps" class="scroll-mt-28 rounded-[2rem] bg-almost-white px-6 py-12 md:px-12 md:py-16" aria-labelledby="how-steps-title">
      <p class="text-sm font-bold uppercase tracking-[0.16em] text-forest">{{ t('how.steps_eyebrow') }}</p>
      <h2 id="how-steps-title" class="mt-3 max-w-3xl font-kharkiv text-3xl leading-tight md:text-4xl">{{ t('how.steps_title') }}</h2>
      <div class="mt-10 grid gap-x-10 gap-y-9 md:grid-cols-2">
        <article v-for="(step, index) in steps" :key="step" class="border-t-2 border-sand-dark pt-6">
          <span class="font-kharkiv text-4xl text-olive">0{{ index + 1 }}</span>
          <h3 class="mt-3 font-montserratRegular text-xl font-bold">{{ t(`how.steps.${step}.title`) }}</h3>
          <p class="mt-3 max-w-lg leading-relaxed text-sage">{{ t(`how.steps.${step}.text`) }}</p>
        </article>
      </div>
    </section>

    <section class="grid gap-8 py-16 md:py-24 lg:grid-cols-[0.75fr_1.25fr] lg:items-center" aria-labelledby="how-privacy-title">
      <div class="flex min-h-56 items-center justify-center rounded-[2rem] bg-sage p-8 text-almost-white">
        <div class="relative grid h-40 w-40 place-items-center rounded-full border-2 border-dashed border-almost-white/70">
          <div class="grid h-20 w-20 place-items-center rounded-full bg-almost-white/15"><AppIcon name="pin" class="h-9 w-9" /></div>
          <span class="absolute -bottom-3 right-[-2rem] rounded-xl bg-almost-white px-3 py-2 text-xs font-bold text-forest shadow-md">{{
            t('how.meters_range')
          }}</span>
        </div>
      </div>
      <div>
        <p class="text-sm font-bold uppercase tracking-[0.16em] text-forest">{{ t('how.privacy_eyebrow') }}</p>
        <h2 id="how-privacy-title" class="mt-3 font-kharkiv text-3xl leading-tight md:text-4xl">{{ t('how.privacy_title') }}</h2>
        <p class="mt-5 max-w-2xl text-lg leading-relaxed text-sage">{{ t('how.privacy_text') }}</p>
        <p class="mt-4 max-w-2xl leading-relaxed text-sage">{{ t('how.route_text') }}</p>
      </div>
    </section>

    <section class="rounded-[2rem] bg-sand-dark/60 px-6 py-10 md:px-12 md:py-12" aria-labelledby="how-gatherings-title">
      <div class="flex flex-col gap-6 md:flex-row md:items-center md:justify-between">
        <div class="max-w-2xl">
          <p class="text-sm font-bold uppercase tracking-[0.16em] text-forest">{{ t('how.gatherings_eyebrow') }}</p>
          <h2 id="how-gatherings-title" class="mt-3 font-kharkiv text-3xl leading-tight md:text-4xl">{{ t('how.gatherings_title') }}</h2>
          <p class="mt-4 leading-relaxed text-sage">{{ t('how.gatherings_text') }}</p>
        </div>
        <AppButton to="/gatherings" variant="secondary" class="w-full md:w-auto">{{ t('how.gatherings_link') }}<span aria-hidden="true">↗</span></AppButton>
      </div>
    </section>

    <section class="py-16 md:py-24" aria-labelledby="how-faq-title">
      <h2 id="how-faq-title" class="font-kharkiv text-3xl md:text-4xl">{{ t('how.faq_title') }}</h2>
      <div class="mt-8 grid gap-3">
        <details v-for="question in questions" :key="question" class="group rounded-2xl bg-almost-white px-5 py-1 md:px-7">
          <summary
            class="flex min-h-16 cursor-pointer list-none items-center justify-between gap-4 py-3 font-bold marker:content-none [&::-webkit-details-marker]:hidden"
          >
            {{ t(`how.faq.${question}.question`) }}
            <AppIcon name="plus" class="h-5 w-5 shrink-0 text-forest transition-transform group-open:rotate-45" />
          </summary>
          <p class="max-w-3xl pb-5 leading-relaxed text-sage">{{ t(`how.faq.${question}.answer`) }}</p>
        </details>
      </div>
    </section>

    <section class="rounded-[2rem] bg-forest px-6 py-12 text-center text-almost-white md:px-12" aria-labelledby="how-cta-title">
      <h2 id="how-cta-title" class="font-kharkiv text-3xl md:text-4xl">{{ t('how.cta_title') }}</h2>
      <p class="mx-auto mt-4 max-w-xl leading-relaxed text-almost-white/85">{{ t('how.cta_text') }}</p>
      <AppButton to="/main" size="lg" block class="mt-7 sm:w-auto">{{ t('how.browse') }}<span aria-hidden="true">↗</span></AppButton>
    </section>
  </div>
</template>

<script setup lang="ts">
const { t } = useI18n();
const steps = ['find', 'respond', 'confirm', 'finish'] as const;
const questions = ['account', 'location', 'finish'] as const;

useHead({
  title: computed(() => t('how.helmet')),
  meta: [{ name: 'description', content: computed(() => t('how.description')) }],
});
</script>

<style scoped>
.radar-face {
  background:
    radial-gradient(circle, rgba(255, 255, 255, 0.1) 0 5%, transparent 6% 100%),
    conic-gradient(from 224deg, rgba(255, 255, 255, 0.12), transparent 24%, transparent 100%);
}
</style>
