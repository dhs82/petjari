<template>
  <div
    v-if="message"
    class="alert mb-4"
    :class="type === 'success' ? 'alert-success' : 'alert-danger'"
    role="alert"
    aria-live="polite"
  >
    {{ message }}
  </div>
</template>

<script setup>
defineProps({
  message: {
    type: String,
    default: '',
  },
  type: {
    type: String,
    default: 'error',
  },
});
</script>
