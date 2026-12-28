import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { zodResolver } from '@hookform/resolvers/zod';
import { AlertCircle, Lock, Mail, Phone, User, UtensilsCrossed } from 'lucide-react';
import { useForm } from 'react-hook-form';
import { toast } from 'sonner';
import { Button } from '../../components/common/Button';
import { FormField } from '../../components/forms/FormField';
import { useAuth } from '../../hooks/useAuth';
import { registerSchema, type RegisterFormValues } from '../../schemas/auth.schema';
import { extractApiError } from '../../utils/apiError';
import { getDefaultRouteForRole } from '../../utils/roleRouting';

export function RegisterPage() {
  const { register: registerAccount } = useAuth();
  const navigate = useNavigate();
  const [serverError, setServerError] = useState<string | null>(null);

  const {
    register,
    handleSubmit,
    setError,
    formState: { errors, isSubmitting },
  } = useForm<RegisterFormValues>({
    resolver: zodResolver(registerSchema),
    defaultValues: {
      fullName: '',
      email: '',
      phoneNumber: '',
      password: '',
      confirmPassword: '',
    },
  });

  const onSubmit = async (values: RegisterFormValues) => {
    setServerError(null);
    try {
      const createdUser = await registerAccount({
        fullName: values.fullName.trim(),
        email: values.email.trim(),
        phoneNumber: values.phoneNumber.trim(),
        password: values.password,
      });
      toast.success(`Welcome to CraveRoute, ${createdUser.fullName}!`);
      navigate(getDefaultRouteForRole(createdUser.role), { replace: true });
    } catch (err) {
      const parsed = extractApiError(err, 'Unable to create account. Please verify your details.');
      Object.entries(parsed.validationErrors).forEach(([field, message]) => {
        if (
          field === 'fullName' ||
          field === 'email' ||
          field === 'phoneNumber' ||
          field === 'password'
        ) {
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
        {/* Visual Side Panel */}
        <div className="relative flex flex-col justify-between overflow-hidden bg-[#1C1E24] p-8 text-white lg:col-span-5 lg:p-10">
          <img
            src="https://images.unsplash.com/photo-1504674900247-0877df9cc836?auto=format&fit=crop&w=900&q=80"
            alt="Fresh gourmet dishes"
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
              Hungry? Let&apos;s get you started.
            </h1>
            <p className="mt-3 text-sm leading-relaxed text-slate-200">
              Create your CraveRoute account to explore nearby kitchens, browse live menus, and save
              your favorite meals.
            </p>
          </div>

          <div className="relative z-10 mt-8 rounded-2xl border border-white/15 bg-black/35 p-4 text-xs text-slate-200 backdrop-blur-xs">
            <p className="font-semibold text-white">Customer Accounts</p>
            <p className="mt-1 leading-relaxed">
              Standard customer accounts are created here. Restaurant and delivery partner accounts
              are onboarded separately.
            </p>
          </div>
        </div>

        {/* Registration Form */}
        <div className="p-8 lg:col-span-7 lg:p-10">
          <div className="mb-6">
            <h2 className="font-display text-2xl font-bold text-[#1C1E24]">Create account</h2>
            <p className="mt-1 text-sm text-[#6B7280]">
              Fill in your details below to start ordering.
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
              label="Full name"
              autoComplete="name"
              placeholder="Aarav Sharma"
              leftIcon={<User className="h-4 w-4" />}
              error={errors.fullName?.message}
              {...register('fullName')}
            />

            <FormField
              label="Email address"
              type="email"
              autoComplete="email"
              placeholder="aarav@example.com"
              leftIcon={<Mail className="h-4 w-4" />}
              error={errors.email?.message}
              {...register('email')}
            />

            <FormField
              label="Phone number"
              type="tel"
              autoComplete="tel"
              placeholder="+91 9876543210"
              leftIcon={<Phone className="h-4 w-4" />}
              helperText="7 to 20 digits, optional leading +, spaces or hyphens"
              error={errors.phoneNumber?.message}
              {...register('phoneNumber')}
            />

            <div className="grid gap-4 sm:grid-cols-2">
              <FormField
                label="Password"
                type="password"
                autoComplete="new-password"
                placeholder="Min 8 characters"
                leftIcon={<Lock className="h-4 w-4" />}
                error={errors.password?.message}
                {...register('password')}
              />

              <FormField
                label="Confirm password"
                type="password"
                autoComplete="new-password"
                placeholder="Repeat password"
                leftIcon={<Lock className="h-4 w-4" />}
                error={errors.confirmPassword?.message}
                {...register('confirmPassword')}
              />
            </div>

            <div className="pt-2">
              <Button type="submit" fullWidth size="lg" isLoading={isSubmitting}>
                Create Account
              </Button>
            </div>
          </form>

          <p className="mt-6 text-center text-sm text-[#6B7280]">
            Already have an account?{' '}
            <Link to="/login" className="font-semibold text-[#F45B27] hover:text-[#DE4A19]">
              Sign in
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}
