import { User } from "firebase/auth";
import { LayoutDashboard, Receipt, Wallet, LogOut, ChevronDown, Moon, Sun } from "lucide-react";
import { logout } from "../firebase";
import { cn } from "../lib/utils";
import React, { useState } from "react";
import { motion, AnimatePresence } from "motion/react";

interface HeaderProps {
  user: User;
  currentView: "dashboard" | "expenses" | "budgets";
  setView: (view: "dashboard" | "expenses" | "budgets") => void;
  isDarkMode: boolean;
  toggleDarkMode: () => void;
}

export default function Header({ user, currentView, setView, isDarkMode, toggleDarkMode }: HeaderProps) {
  const [showDropdown, setShowDropdown] = useState(false);

  return (
    <header className="bg-white dark:bg-slate-900 border-b border-slate-200 dark:border-slate-800 sticky top-0 z-40 transition-colors">
      <div className="max-w-4xl mx-auto px-4 h-16 flex items-center justify-between">
        <div className="flex items-center gap-3">
          <div className="w-8 h-8 bg-indigo-600 rounded-lg flex items-center justify-center text-white font-bold">
            $
          </div>
          <span className="text-xl font-bold tracking-tight text-slate-900 dark:text-white">XP</span>
        </div>

        {/* Desktop Nav */}
        <nav className="hidden md:flex items-center gap-1">
          <NavButton 
            active={currentView === "dashboard"} 
            onClick={() => setView("dashboard")}
            icon={<LayoutDashboard size={18} />}
            label="Overview"
          />
          <NavButton 
            active={currentView === "expenses"} 
            onClick={() => setView("expenses")}
            icon={<Receipt size={18} />}
            label="Expenses"
          />
          <NavButton 
            active={currentView === "budgets"} 
            onClick={() => setView("budgets")}
            icon={<Wallet size={18} />}
            label="Budgets"
          />
        </nav>

        <div className="flex items-center gap-3">
          <button
            onClick={toggleDarkMode}
            className="p-2 rounded-xl text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors"
            title="Toggle theme"
          >
            {isDarkMode ? <Sun size={20} /> : <Moon size={20} />}
          </button>

          <div className="relative">
            <button 
              onClick={() => setShowDropdown(!showDropdown)}
              className="flex items-center gap-2 p-1 pl-2 bg-slate-50 dark:bg-slate-800 border border-slate-100 dark:border-slate-700 rounded-full hover:bg-slate-100 dark:hover:bg-slate-700 transition-colors"
            >
              <span className="text-sm font-medium hidden sm:block text-slate-900 dark:text-slate-100">
                {user.displayName?.split(' ')[0]}
              </span>
              <img 
                src={user.photoURL || `https://ui-avatars.com/api/?name=${user.displayName}`} 
                className="w-8 h-8 rounded-full border border-white dark:border-slate-700"
                alt={user.displayName || "User"}
                referrerPolicy="no-referrer"
              />
              <ChevronDown size={14} className={cn("text-slate-400 transition-transform", showDropdown && "rotate-180")} />
            </button>

            <AnimatePresence>
              {showDropdown && (
                <>
                  <div className="fixed inset-0 z-10" onClick={() => setShowDropdown(false)} />
                  <motion.div
                    initial={{ opacity: 0, scale: 0.95, y: 10 }}
                    animate={{ opacity: 1, scale: 1, y: 0 }}
                    exit={{ opacity: 0, scale: 0.95, y: 10 }}
                    className="absolute right-0 mt-2 w-48 bg-white dark:bg-slate-900 rounded-2xl shadow-xl border border-slate-100 dark:border-slate-800 p-2 z-20"
                  >
                    <div className="px-4 py-3 border-b border-slate-50 dark:border-slate-800 mb-2">
                      <p className="text-xs font-medium text-slate-400 uppercase tracking-wider mb-1">Signed in as</p>
                      <p className="text-sm font-semibold truncate leading-tight dark:text-slate-100">{user.email}</p>
                    </div>
                    <button
                      onClick={() => { setShowDropdown(false); logout(); }}
                      className="w-full flex items-center gap-3 px-4 py-3 text-sm font-medium text-red-500 hover:bg-red-50 dark:hover:bg-red-900/20 rounded-xl transition-colors"
                    >
                      <LogOut size={16} />
                      Sign Out
                    </button>
                  </motion.div>
                </>
              )}
            </AnimatePresence>
          </div>
        </div>
      </div>
    </header>
  );
}

function NavButton({ active, onClick, icon, label }: { active: boolean, onClick: () => void, icon: React.ReactNode, label: string }) {
  return (
    <button
      onClick={onClick}
      className={cn(
        "flex items-center gap-2 px-4 py-2 rounded-xl text-sm font-semibold transition-all",
        active 
          ? "bg-indigo-50 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-400 shadow-sm" 
          : "text-slate-500 hover:text-slate-900 dark:hover:text-white hover:bg-slate-50 dark:hover:bg-slate-800"
      )}
    >
      {icon}
      {label}
    </button>
  );
}
