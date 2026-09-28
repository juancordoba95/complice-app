const VARIANTS = {
  primary:
    'bg-coral-500 text-white shadow-md shadow-coral-500/25 hover:bg-coral-600 disabled:bg-coral-400/60 disabled:shadow-none',
  secondary: 'bg-white text-cocoa-900 ring-1 ring-blush-200 hover:bg-blush-100 disabled:text-cocoa-700/50',
}

export default function Button({ variant = 'primary', loading = false, className = '', children, disabled, ...props }) {
  return (
    <button
      type="button"
      disabled={disabled || loading}
      className={`inline-flex w-full items-center justify-center gap-2 rounded-2xl px-5 py-3.5 font-semibold transition-colors disabled:cursor-not-allowed ${VARIANTS[variant]} ${className}`}
      {...props}
    >
      {loading && (
        <span className="size-4 animate-spin rounded-full border-2 border-current border-t-transparent" aria-hidden="true" />
      )}
      {children}
    </button>
  )
}
