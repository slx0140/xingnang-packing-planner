<template>
  <div class="page page-narrow">
    <div class="card not-found-card">
      <EmptyState
        title="没有找到这个页面"
        description="地址可能输错了，或者这段内容已经被删除。可以回到工作台，继续准备你的旅行。"
      >
        <router-link to="/dashboard" class="btn btn-primary">返回工作台</router-link>
        <router-link to="/trips" class="btn btn-secondary">我的旅行</router-link>
      </EmptyState>
    </div>
  </div>
</template>

<script setup>
import EmptyState from '../components/EmptyState.vue'
</script>

<style scoped>
.not-found-card {
  margin-top: 40px;
  padding: 20px;
}
</style>
