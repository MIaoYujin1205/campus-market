<script setup>
defineProps({ name: { type: String, required: true } })
</script>

<template>
  <svg class="category-icon" viewBox="0 0 64 64" fill="none" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
    <g v-if="name === '数码电子'" stroke="#2456a4">
      <rect width="64" height="64" rx="21" fill="#e7f1ff" stroke="none"/>
      <path d="M15 37v-6a17 17 0 0 1 34 0v6" stroke-width="5"/>
      <rect x="13" y="31" width="13" height="19" rx="5" fill="#72abff"/>
      <rect x="38" y="31" width="13" height="19" rx="5" fill="#72abff"/>
      <path d="M20 35v10m24-10v10" stroke="#eff7ff"/>
    </g>
    <g v-else-if="name === '图书教材'" stroke="#995020">
      <rect width="64" height="64" rx="21" fill="#fff1da" stroke="none"/>
      <path d="M13 18q9-4 19 2 11-6 19-2v30q-10-3-19 2-10-5-19-2z" fill="#ffb24f"/>
      <path d="M17 14q9-2 15 4 6-6 15-4v28q-9-1-15 5-6-6-15-5z" fill="#fffdf5"/>
      <path d="M32 18v28M22 23l5 2m-5 5 5 2M38 22l4-2" stroke="#d68c42"/>
    </g>
    <g v-else-if="name === '生活用品'" stroke="#107864">
      <rect width="64" height="64" rx="21" fill="#dcf7ed" stroke="none"/>
      <path d="M29 30l-9 12h12l4 7M21 50h23" stroke-width="4"/>
      <circle cx="20" cy="42" r="4" fill="#ffdd74"/>
      <g transform="rotate(29 36 26)">
        <circle cx="36" cy="30" r="7" fill="#ffda64"/>
        <path d="M20 30q2-17 16-17t16 17z" fill="#5ad2ad"/>
        <path d="M30 20l-3 4" stroke="white"/>
      </g>
    </g>
    <g v-else-if="name === '服饰鞋包'" stroke="#ad5064">
      <rect width="64" height="64" rx="21" fill="#ffebef" stroke="none"/>
      <path d="M25 15q7 12 14 0l8 3 8 10-9 7-4-4v18H22V31l-4 4-9-7 8-10z" fill="#ff99a8"/>
      <path d="M24 15q8 18 16 0M33 31h6v5l-3 2-3-2z" stroke="#fff7e7"/>
    </g>
    <g v-else-if="name === '运动户外'" stroke="#a04524">
      <rect width="64" height="64" rx="21" fill="#ffecdf" stroke="none"/>
      <g transform="rotate(-26 32 32)">
        <circle cx="32" cy="32" r="18" fill="#ff9757"/>
        <path d="M14 32h36M32 14v36M21 18q12 14 0 28m22-28q-12 14 0 28"/>
      </g>
    </g>
    <g v-else-if="name === '学习文具'" stroke="#6947a1">
      <rect width="64" height="64" rx="21" fill="#f0ebff" stroke="none"/>
      <path d="M15 50l3-12 24-24q3-2 8 3t1 7L27 48Z" fill="#bba3ff"/>
      <path d="M15 50l3-12 9 10Z" fill="#fff3c4"/><path d="M38 18l9 10"/>
      <path d="M23 38l14-14" stroke="white"/>
      <path d="M16 16v10m-5-5h10m20 24h9"/>
    </g>
    <g v-else-if="name === '全部分类'" stroke="#33717a">
      <rect width="64" height="64" rx="21" fill="#e6f4f7" stroke="none"/>
      <rect x="15" y="15" width="14" height="14" rx="4" fill="#9ddcde"/>
      <rect x="35" y="15" width="14" height="14" rx="4" fill="#fff"/>
      <rect x="15" y="35" width="14" height="14" rx="4" fill="#fff"/>
      <rect x="35" y="35" width="14" height="14" rx="4" fill="#9ddcde"/>
    </g>
    <g v-else stroke="#826339">
      <rect width="64" height="64" rx="21" fill="#faf1e4" stroke="none"/>
      <path d="M14 22l18-9 18 9v20l-18 9-18-9z" fill="#f2c887"/>
      <path d="M14 22l18 9 18-9-18-9z" fill="#fff4cf"/>
      <path d="M32 31v20M23 18l18 9v8"/>
    </g>
  </svg>
</template>
