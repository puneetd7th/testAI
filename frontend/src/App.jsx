import { Routes, Route, Navigate } from 'react-router-dom'
import { useAuthStore } from './hooks/useStore'
import ChatPage from './pages/ChatPage'
import LoginPage from './pages/LoginPage'
import RegisterPage from './pages/RegisterPage'

function PrivateRoute({ children }) {
  const isAuthenticated = useAuthStore((s) => s.isAuthenticated)
  return isAuthenticated ? children : <Navigate to="/login" replace />
}

export default function App() {
  return (
    <Routes>
      <Route path="/login"    element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/*"        element={<PrivateRoute><ChatPage /></PrivateRoute>} />
    </Routes>
  )
}
