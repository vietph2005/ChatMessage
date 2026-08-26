import React from 'react';
import { ShieldCheck, Lock } from 'lucide-react';

export const E2eeBanner: React.FC = () => {
  return (
    <div className="flex items-center justify-center gap-2 py-2 px-4 bg-emerald-500/10 border-b border-emerald-500/20 text-emerald-400 text-xs font-medium backdrop-blur-sm select-none">
      <Lock className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
      <span>Cuộc trò chuyện được mã hóa đầu cuối (E2EE) • Không ai khác có thể xem nội dung</span>
      <ShieldCheck className="w-3.5 h-3.5 text-emerald-400 shrink-0" />
    </div>
  );
};
