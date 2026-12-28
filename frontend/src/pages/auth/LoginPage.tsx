import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { zodResolver } from '@hookform/resolvers/zod';
import { AlertCircle, Lock, Mail, UtensilsCrossed } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { Button } from '../../components/common/Button';
import { FormField } from '../../components/forms/FormField';
import { useAuth } from '../../hooks/useAuth';
import { loginSchema, type LoginFormValues } from '../../schemas/auth.schema';
import { extractApiError } from '../../utils/apiError';
import { getDefaultRouteForRole } from '../../utils/roleRouting';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [serverError, setServerError] = useState<string | null>(null);

  const fromPath = (location.state as { from?: string } | null)?.from;

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<LoginFormValues>({
    resolver: zodResolver(loginSchema),
    defaultValues: { email: '', password: '' },
  });

  const onSubmit = async (values: LoginFormValues) => {
    setServerError(null);
    try {
      const authenticatedUser = await login({
        email: values.email.trim(),
        password: values.password,
      });
      toast.success(`Welcome back, ${authenticatedUser.fullName}!`);
      const target = fromPath || getDefaultRouteForRole(authenticatedUser.role);
      navigate(target, { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to sign in. Please check your credentials.');
      Object.entries(parsed.validationErrors).forEach(([field, message]) => {
        if (field === 'email' || field === 'password') {
          setError(field, { type: 'server', message });
        }
      });
      setServerError(parsed.message);
      toast.error(parsed.message);
    }
  };

  return (
    <div className="mx-auto flex min-h-[calc(100vh-10rem)] max-w-5xl items-center px-4 py-10 sm:px-6 lg:px-8">
      <div className="grid w-full overflow-hidden rounded-3xl border border-[#EAE6DF] bg-white shadow-sm lg:grid-cols-12">
        {/* Visual Food Side Panel */}
        <div className="relative flex flex-col justify-between overflow-hidden bg-[#1C1E24] p-8 text-white lg:col-span-5 lg:p-10">
          <img
            src="https://images.unsplash.com/photo-1555396273-367ea4eb4db5?auto=format&fit=crop&w=900&q=80"
            alt="Restaurant dining spread"
            className="absolute inset-0 h-full w-full object-cover opacity-30"
          />
          <div className="relative z-10">
            <div className="inline-flex items-center gap-2.5">
              <span className="flex h-10 w-10 items-center justify-center rounded-xl bg-[#F45B27]">
                <UtensilsCrossed className="h-5 w-5 text-white" />
              </span>
              <span className="font-display text-xl font-extrabold">CraveRoute</span>
            </div>

            <h1 className="mt-8 font-display text-3xl font-extrabold leading-tight">
              Great food is just a click away.
            </h1>
            <p className="mt-3 text-sm leading-relaxed text-slate-200">
              Sign in to reorder your favorites, save delivery addresses, or manage your partner
              storefront.
            </p>
          </div>

          <div className="relative z-10 mt-8 rounded-2xl border border-white/15 bg-black/35 p-4 text-xs text-slate-200 backdrop-blur-xs">
            <p className="font-semibold text-white">Handpicked Local Kitchens</p>
            <p className="mt-1">
              Discover fresh biryanis, artisan pizzas, bowls, and desserts delivered across your
              neighborhood.
            </p>
          </div>
        </div>

        {/* Form Panel */}
        <div className="p-8 lg:col-span-7 lg:p-10">
          <div className="mb-6">
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">Sign in</h2>
            <p className="mt-1 text-sm text-[#6B7280]">
              Enter your email and password to access your account.
            </p>
          </div>

          {serverError ? (
            <div
              role="alert"
              className="mb-5 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-[#DC2626]"
            >
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" />
              <span>{serverError}</span>
            </div>
          ) : null}

          <form onSubmit={handleSubmit(onSubmit)} className="space-y-4" noValidate>
            <FormField
              label="Email address"
              type="email"
              autoComplete="email"
              placeholder="you@example.com"
              leftIcon={<Mail className="h-4 w-4" />}
              error={errors.email?.message}
              {...register('email')}
            />

            <FormField
              label="Password"
              type="password"
              autoComplete="current-password"
              placeholder="Enter your password"
              leftIcon={<Lock className="h-4 w-4" />}
              error={errors.password?.message}
              {...register('password')}
            />

            <div className="pt-2">
              <Button type="submit" fullWidth size="lg" isLoading={isSubmitting}>
                Sign In
              </Button>
            </div>
          </form>

          <p className="mt-6 text-center text-sm text-[#6B7280]">
            New to CraveRoute?{' '}
            <Link to="/register" className="font-semibold text-[#F45B27] hover:text-[#DE4A19]">
              Create an account
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
