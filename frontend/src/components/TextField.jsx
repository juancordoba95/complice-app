export default function TextField({ label, id, className = '', ...props }) {
  return (
    <label htmlFor={id} className="block">
      <span className="mb-1.5 block text-sm font-medium text-cocoa-700">{label}</span>
      <input
        id={id}
        className={`w-full rounded-2xl border border-blush-200 bg-white px-4 py-3 text-base text-cocoa-900 outline-none placeholder:text-cocoa-700/40 focus:border-coral-400 focus:ring-4 focus:ring-coral-400/15 ${className}`}
        {...props}
      />
    </label>
  )
}
