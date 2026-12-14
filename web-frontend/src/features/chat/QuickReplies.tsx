interface QuickRepliesProps {
  replies: string[];
  onPick: (text: string) => void;
}

/** One-tap messages for the usual questions, shown above the box. */
export function QuickReplies({ replies, onPick }: QuickRepliesProps) {
  if (replies.length === 0) return null;
  return (
    <div className="quick-replies" role="group" aria-label="Quick replies">
      {replies.map((reply) => (
        <button key={reply} type="button" onClick={() => onPick(reply)}>
          {reply}
        </button>
      ))}
    </div>
  );
}
