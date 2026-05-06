import { motion, AnimatePresence } from "motion/react";
import { LogIn, ShieldCheck, Moon, Sun, AlertCircle, Loader2 } from "lucide-react";
import { signInWithGoogle } from "../firebase";
import React, { useState } from "react";

interface AuthProps {
  isDarkMode: boolean;
  toggleDarkMode: () => void;
}

export default function Auth({ isDarkMode, toggleDarkMode }: AuthProps) {
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleSignIn = async () => {
    setIsLoading(true);
    setError(null);
    try {
      await signInWithGoogle();
    } catch (err: any) {
      console.error("Sign in error:", err);
      if (err.code === "auth/unauthorized-domain") {
        setError("This domain is not authorized in Firebase. Please add your Vercel URL to 'Authorized Domains' in the Firebase Console.");
      } else {
        setError(err.message || "An unexpected error occurred during sign in.");
      }
    } finally {
      setIsLoading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#f8fafc] dark:bg-slate-950 flex flex-col items-center justify-center p-4 transition-colors">
      <div className="absolute top-8 right-8">
        <button
          onClick={toggleDarkMode}
          className="p-2 rounded-xl text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
        >
          {isDarkMode ? <Sun size={20} /> : <Moon size={20} />}
        </button>
      </div>

      <motion.div 
        initial={{ opacity: 0, scale: 0.95 }}
        animate={{ opacity: 1, scale: 1 }}
        className="w-full max-w-md bg-white dark:bg-slate-900 rounded-[32px] p-8 shadow-sm border border-slate-100 dark:border-slate-800 text-center transition-colors"
      >
        <div className="w-16 h-16 bg-indigo-600 rounded-lg flex items-center justify-center mx-auto mb-6 shadow-lg shadow-indigo-100 dark:shadow-none">
          <ShieldCheck className="text-white" size={32} />
        </div>
        
        <h1 className="text-3xl font-bold tracking-tight mb-2 text-slate-900 dark:text-white">XP</h1>
        <p className="text-slate-500 dark:text-slate-400 mb-8 max-w-[280px] mx-auto text-sm leading-relaxed">
          The refined way to manage your expenses and master your finances.
        </p>

        <AnimatePresence>
          {error && (
            <motion.div 
              initial={{ opacity: 0, y: -10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0, y: -10 }}
              className="mb-6 p-4 bg-rose-50 dark:bg-rose-900/20 border border-rose-100 dark:border-rose-900/30 rounded-2xl flex items-start gap-3 text-left"
            >
              <AlertCircle className="text-rose-500 shrink-0 mt-0.5" size={18} />
              <p className="text-xs font-medium text-rose-600 dark:text-rose-400 leading-relaxed">
                {error}
              </p>
            </motion.div>
          )}
        </AnimatePresence>

        <button
          onClick={handleSignIn}
          disabled={isLoading}
          className="w-full bg-indigo-600 text-white rounded-xl py-4 px-6 font-semibold flex items-center justify-center gap-3 hover:bg-indigo-700 transition-all shadow-md shadow-indigo-100 dark:shadow-none disabled:opacity-70 disabled:cursor-not-allowed"
        >
          {isLoading ? (
            <Loader2 className="animate-spin" size={20} />
          ) : (
            <LogIn size={20} />
          )}
          {isLoading ? "Connecting..." : "Continue with Google"}
        </button>

        <p className="mt-8 text-xs text-slate-400 dark:text-slate-600">
          Secure, private, and encrypted. Your data belongs to you.
        </p>
      </motion.div>
    </div>
  );
}
