<script setup>
import { computed } from 'vue';
import { petPolicyStatus } from '../utils/pet-policy';

const props = defineProps({
  policy: { type: [Object, Boolean], default: null },
  compact: { type: Boolean, default: false },
});

const status = computed(() => petPolicyStatus(props.policy));
</script>

<template>
  <span
    class="pet-policy-badge"
    :class="[`pet-policy-badge--${status.key}`, { 'pet-policy-badge--compact': compact }]"
    :title="status.description"
  >
    <span aria-hidden="true">{{
      status.key === 'allowed' ? '🐾' : status.key === 'denied' ? '×' : '?'
    }}</span>
    {{ status.label }}
  </span>
</template>

<style scoped>
.pet-policy-badge {
  display: inline-flex;
  align-items: center;
  gap: 0.3rem;
  min-height: 30px;
  padding: 0.25rem 0.65rem;
  border: 1px solid transparent;
  border-radius: 999px;
  font-size: 0.78rem;
  font-weight: 800;
  line-height: 1.25;
}

.pet-policy-badge--allowed {
  border-color: #8bc4b6;
  background: #e8f5f1;
  color: #0d5b4d;
}

.pet-policy-badge--denied {
  border-color: #e4a29f;
  background: #fff0ef;
  color: #9e2f2b;
}

.pet-policy-badge--unknown {
  border-color: #c3bbb0;
  background: #f5f2ed;
  color: #5c554c;
}

.pet-policy-badge--compact {
  min-height: 24px;
  padding: 0.15rem 0.5rem;
  font-size: 0.7rem;
}
</style>
