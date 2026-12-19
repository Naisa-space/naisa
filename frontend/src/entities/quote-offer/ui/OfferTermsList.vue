<script setup lang="ts">
import { codeLabel, formatWon, vehicleSizeLabels } from '../lib/labels'
import type { OfferTermsView } from '../model/types'

/** 견적의 금액과 조건. 조건부 추가 비용은 총액과 섞이지 않게 따로 보여 준다. */
defineProps<{ terms: Omit<OfferTermsView, 'validUntil'>; serviceOptions?: { code: string; label: string }[] }>()
</script>

<template>
  <div class="grid gap-5 text-gray700-psm">
    <table class="w-full">
      <caption class="sr-only">확정 총액 구성</caption>
      <tbody>
        <tr>
          <th scope="row" class="py-1 pr-3 text-left font-normal">기본 비용</th>
          <td class="py-1 text-right whitespace-nowrap">{{ formatWon(terms.baseWon) }}</td>
        </tr>
        <tr v-for="(line, index) in terms.details" :key="`d${index}`">
          <th scope="row" class="py-1 pr-3 text-left font-normal break-words">{{ line.name }}</th>
          <td class="py-1 text-right whitespace-nowrap">{{ formatWon(line.amountWon) }}</td>
        </tr>
        <tr v-for="(line, index) in terms.fixedExtras" :key="`f${index}`">
          <th scope="row" class="py-1 pr-3 text-left font-normal break-words">{{ line.name }} <span class="text-gray500-small">확정 추가</span></th>
          <td class="py-1 text-right whitespace-nowrap">{{ formatWon(line.amountWon) }}</td>
        </tr>
      </tbody>
      <tfoot class="border-t border-gray200">
        <tr>
          <th scope="row" class="pt-2 text-left text-black-h4">확정 총액</th>
          <td class="pt-2 text-right text-black-h3 whitespace-nowrap text-evergreen" data-testid="terms-total">{{ formatWon(terms.totalWon) }}</td>
        </tr>
      </tfoot>
    </table>
    <div>
      <h3 class="text-black-h4">조건부 추가 비용 <span class="text-gray500-small">총액에 포함되지 않아요</span></h3>
      <p v-if="terms.conditionalExtras.length === 0" class="mt-1">없음</p>
      <ul v-else class="mt-1 grid gap-1">
        <li v-for="(line, index) in terms.conditionalExtras" :key="index" class="break-words">
          {{ line.name }} {{ formatWon(line.amountWon) }} · {{ line.condition }}
        </li>
      </ul>
    </div>
    <dl class="grid gap-3 sm:grid-cols-3">
      <div>
        <dt class="text-black-h4">차량·인원</dt>
        <dd>{{ vehicleSizeLabels[terms.transport.vehicleSize] }} {{ terms.transport.vehicleCount }}대 · {{ terms.transport.crewCount }}명</dd>
      </div>
      <div>
        <dt class="text-black-h4">포함 서비스</dt>
        <dd>{{ terms.includedServices.map((code) => codeLabel(serviceOptions, code)).join(', ') || '없음' }}</dd>
      </div>
      <div>
        <dt class="text-black-h4">유효기간</dt>
        <dd>{{ terms.validUntilDate }}까지</dd>
      </div>
    </dl>
  </div>
</template>
