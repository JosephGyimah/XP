import { onAuthStateChanged, User } from "firebase/auth";
import { doc, getDoc, setDoc } from "firebase/firestore";
import { motion, AnimatePresence } from "motion/react";
import { useEffect, useState } from "react";
import { LayoutDashboard, Receipt, Wallet } from "lucide-react";
import { auth, db, serverTimestamp } from "./firebase";
import { OperationType, UserProfile } from "./types";
import { handleFirestoreError, cn } from "./lib/utils";
import Auth from "./components/Auth";
import Header from "./components/Header";
import Dashboard from "./components/Dashboard";
import Expenses from "./components/Expenses";
import Budgets from "./components/Budgets";

type View = "dashboard" | "expenses" | "budgets";

export default function App() {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);
  const [currentView, setCurrentView] = useState<View>("dashboard");
  const [isDarkMode, setIsDarkMode] = useState(() => {
    if (typeof window !== "undefined") {
      const saved = localStorage.getItem("theme");
      return saved === "dark" || (!saved && window.matchMedia("(prefers-color-scheme: dark)").matches);
    }
    return false;
  });

  useEffect(() => {
    if (isDarkMode) {
      document.documentElement.classList.add("dark");
      localStorage.setItem("theme", "dark");
    } else {
      document.documentElement.classList.remove("dark");
      localStorage.setItem("theme", "light");
    }
  }, [isDarkMode]);

  useEffect(() => {
    const unsubscribe = onAuthStateChanged(auth, async (firebaseUser) => {
      if (firebaseUser) {
        // Ensure user profile exists in Firestore
        const userRef = doc(db, "users", firebaseUser.uid);
        try {
          const userDoc = await getDoc(userRef);
          if (!userDoc.exists()) {
            const profile: UserProfile = {
              uid: firebaseUser.uid,
              email: firebaseUser.email || "",
              displayName: firebaseUser.displayName || "",
              photoURL: firebaseUser.photoURL || "",
              createdAt: serverTimestamp(),
            };
            await setDoc(userRef, profile);
          }
        } catch (error) {
          console.error("Error setting up user profile:", error);
          // Don't use handleFirestoreError here as it's not a direct crash-worthy write
        }
        setUser(firebaseUser);
      } else {
        setUser(null);
      }
      setLoading(false);
    });

    return () => unsubscribe();
  }, []);

  if (loading) {
    return (
      <div className="flex items-center justify-center min-h-screen bg-[#f8fafc] dark:bg-slate-950 transition-colors">
        <motion.div
          animate={{ rotate: 360 }}
          transition={{ duration: 1, repeat: Infinity, ease: "linear" }}
          className="w-8 h-8 border-2 border-slate-200 dark:border-slate-800 border-t-indigo-600 rounded-full"
        />
      </div>
    );
  }

  if (!user) {
    return <Auth isDarkMode={isDarkMode} toggleDarkMode={() => setIsDarkMode(!isDarkMode)} />;
  }

  return (
    <div className="min-h-screen bg-[#f8fafc] dark:bg-slate-950 font-sans text-slate-900 dark:text-slate-100 pb-20 transition-colors">
      <Header 
        user={user} 
        currentView={currentView} 
        setView={setCurrentView} 
        isDarkMode={isDarkMode}
        toggleDarkMode={() => setIsDarkMode(!isDarkMode)}
      />
      
      <main className="max-w-4xl mx-auto px-4 py-8">
        <AnimatePresence mode="wait">
          <motion.div
            key={currentView}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -10 }}
            transition={{ duration: 0.2 }}
          >
            {currentView === "dashboard" && <Dashboard userId={user.uid} isDarkMode={isDarkMode} />}
            {currentView === "expenses" && <Expenses userId={user.uid} />}
            {currentView === "budgets" && <Budgets userId={user.uid} />}
          </motion.div>
        </AnimatePresence>
      </main>

      {/* Bottom Mobile Nav */}
      <nav className="fixed bottom-0 left-0 right-0 bg-white dark:bg-slate-900 border-t border-slate-200 dark:border-slate-800 md:hidden flex justify-around p-3 z-50 transition-colors">
        <button 
          onClick={() => setCurrentView("dashboard")}
          className={cn(
            "p-2 rounded-xl transition-colors", 
            currentView === "dashboard" 
              ? "bg-indigo-50 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-400" 
              : "text-slate-400 dark:text-slate-500"
          )}
        >
          <div className="flex flex-col items-center">
            <LayoutDashboard size={20} />
            <span className="text-[10px] mt-1 font-bold uppercase tracking-wider">Overview</span>
          </div>
        </button>
        <button 
          onClick={() => setCurrentView("expenses")}
          className={cn(
            "p-2 rounded-xl transition-colors", 
            currentView === "expenses" 
              ? "bg-indigo-50 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-400" 
              : "text-slate-400 dark:text-slate-500"
          )}
        >
          <div className="flex flex-col items-center">
            <Receipt size={20} />
            <span className="text-[10px] mt-1 font-bold uppercase tracking-wider">Expenses</span>
          </div>
        </button>
        <button 
          onClick={() => setCurrentView("budgets")}
          className={cn(
            "p-2 rounded-xl transition-colors", 
            currentView === "budgets" 
              ? "bg-indigo-50 dark:bg-indigo-900/30 text-indigo-700 dark:text-indigo-400" 
              : "text-slate-400 dark:text-slate-500"
          )}
        >
          <div className="flex flex-col items-center">
            <Wallet size={20} />
            <span className="text-[10px] mt-1 font-bold uppercase tracking-wider">Budgets</span>
          </div>
        </button>
      </nav>
    </div>
  );
}

