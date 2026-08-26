import React, { useState, useRef, useEffect } from 'react';
import { MoreHorizontal, Trash2, Undo2 } from 'lucide-react';

interface MessageActionMenuProps {
  isOutbound: boolean;
  onUnsend?: () => void;
  onDeleteForMe: () => void;
}

export const MessageActionMenu: React.FC<MessageActionMenuProps> = ({
  isOutbound,
  onUnsend,
  onDeleteForMe,
}) => {
  const [isOpen, setIsOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    };
    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  return (
    <div className="relative inline-block text-left" ref={menuRef}>
      <button
        onClick={() => setIsOpen(!isOpen)}
        className="p-1 rounded-full text-slate-400 hover:text-slate-200 hover:bg-slate-700/60 opacity-0 group-hover:opacity-100 transition-opacity"
        title="Tùy chọn tin nhắn"
      >
        <MoreHorizontal className="w-4 h-4" />
      </button>

      {isOpen && (
        <div
          className={`absolute z-50 ${
            isOutbound ? 'right-0' : 'left-0'
          } mt-1 w-52 rounded-xl bg-slate-800 border border-slate-700 shadow-xl py-1 text-xs text-slate-200 backdrop-blur-md`}
        >
          {isOutbound && onUnsend && (
            <button
              onClick={() => {
                setIsOpen(false);
                onUnsend();
              }}
              className="w-full flex items-center gap-2.5 px-3.5 py-2 hover:bg-slate-700/80 text-rose-400 hover:text-rose-300 font-medium transition-colors text-left"
            >
              <Undo2 className="w-4 h-4 text-rose-400" />
              <span>Thu hồi cho mọi người</span>
            </button>
          )}

          <button
            onClick={() => {
              setIsOpen(false);
              onDeleteForMe();
            }}
            className="w-full flex items-center gap-2.5 px-3.5 py-2 hover:bg-slate-700/80 text-slate-300 hover:text-slate-100 transition-colors text-left"
          >
            <Trash2 className="w-4 h-4 text-slate-400" />
            <span>Xóa ở phía tôi</span>
          </button>
        </div>
      )}
    </div>
  );
};
