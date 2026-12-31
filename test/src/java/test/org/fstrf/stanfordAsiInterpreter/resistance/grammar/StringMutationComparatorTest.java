/**
Copyright 2017 Frontier Science & Technology Research Foundation

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.

ADDITIONAL DISCLAIMER:
In addition to the standard warranty exclusions and limitations of 
liability set forth in sections 7, 8 and 9 of the Apache 2.0 license 
that governs the use and development of this software, Frontier Science 
& Technology Research Foundation disclaims any liability for use of 
this software for patient care or in clinical settings. This software 
was developed solely for use in medical and public health research, and 
was not intended, designed, or validated to guide patient care.
*/ 



package test.org.fstrf.stanfordAsiInterpreter.resistance.grammar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.fstrf.stanfordAsiInterpreter.resistance.grammar.StringMutationComparator;

import junit.framework.TestCase;

@SuppressWarnings("all") public class StringMutationComparatorTest extends TestCase {
	private StringMutationComparator strictComparator, lenientComparator;
	
	public void setUp() {
		this.strictComparator = new StringMutationComparator(true);
		this.lenientComparator = new StringMutationComparator(false);
	}
	
	public void testCompareEqualMutations() {
		assertEquals(0, this.strictComparator.compare("41L","41L"));
		assertEquals(0, this.strictComparator.compare("Y41L","41L"));
		
		assertEquals(0, this.lenientComparator.compare("41L","41L"));
		assertEquals(0, this.lenientComparator.compare("Y41L","41L"));
		assertEquals(0, this.lenientComparator.compare("Y41LC","41L"));
		assertEquals(0, this.lenientComparator.compare("Y41L","41LC"));
		assertEquals(0, this.lenientComparator.compare("Y41LP","41LC"));
	}
	
	public void testCompareNonEqualMutations() {
		assertNotSame(new Integer(0), new Integer(this.strictComparator.compare("41L","41P")));
		assertNotSame(new Integer(0), new Integer(this.strictComparator.compare("41L","41LP")));
		assertNotSame(new Integer(0), new Integer(this.strictComparator.compare("Y41L","41LP")));
		assertNotSame(new Integer(0), new Integer(this.strictComparator.compare("Y41L","Y52L")));
		
		assertNotSame(new Integer(0), new Integer(this.lenientComparator.compare("Y41L","41P")));
		assertNotSame(new Integer(0), new Integer(this.lenientComparator.compare("Y41LP","41TL")));
		assertNotSame(new Integer(0), new Integer(this.lenientComparator.compare("Y41L","Y52L")));
	}

	/**
	 * The comparator reads mutations without a regular expression, for speed. It must accept the same
	 * Strings and give the same order as this pattern.
	 */
	public void testSameAsPattern() {
		String aminoAcids = "ACDEFGHIKLMNPQRSTVWYZdi";
		Pattern pattern = Pattern.compile("[A-Z]?(\\d+)([" + aminoAcids + "]+)");
		String[] fixed = {"", "L", "41", "41*", "41L*", "*41L", "YY41L", "4 41L", "41 L", "Y041LL", "4X41L", "41LX", "y41L", "41l"};
		List<String> mutations = new ArrayList<>(Arrays.asList(fixed));
		Random random = new Random(41);
		String chars = "0144" + aminoAcids + "X*y ";
		for (int i = 0; i < 300; i ++) {
			StringBuilder text = new StringBuilder(random.nextBoolean() ? "" : "41");
			for (int j = random.nextInt(6); j >= 0; j --) {
				text.append(chars.charAt(random.nextInt(i % 2 == 0 ? 8 : chars.length())));
			}
			mutations.add(text.toString());
		}
		for (String m1 : mutations) {
			assertEquals(m1, pattern.matcher(m1).matches(), this.strictComparator.isMutationValid(m1));
			Matcher matcher = pattern.matcher(m1);
			String inverted = null;
			if (matcher.find()) {
				SortedSet<Character> others = characters(aminoAcids);
				others.removeAll(characters(matcher.group(2)));
				inverted = others.stream().map(String::valueOf).collect(Collectors.joining("", matcher.group(1), ""));
			}
			String actual = null;
			try {
				actual = this.strictComparator.invertMutation(m1);
			} catch (IllegalArgumentException e) {
				assertEquals("Invalid invertMutation paramter: " + m1, e.getMessage());
			}
			assertEquals(m1, inverted, actual);
			for (String m2 : mutations) {
				Matcher matcher1 = pattern.matcher(m1), matcher2 = pattern.matcher(m2);
				String message = m1 + ", " + m2;
				if (!matcher1.find() || !matcher2.find()) {
					try {
						this.strictComparator.compare(m1, m2);
					} catch (RuntimeException e) {
						assertEquals("Invalid String formated mutations: " + message, e.getMessage());
						continue;
					}
					fail(message);
				}
				int byCodon = Integer.valueOf(matcher1.group(1)).compareTo(Integer.valueOf(matcher2.group(1)));
				SortedSet<Character> set1 = characters(matcher1.group(2)), set2 = characters(matcher2.group(2));
				SortedSet<Character> shared = new TreeSet<>(set1);
				shared.retainAll(set2);
				int byAminoAcids = set1.toString().compareTo(set2.toString());
				boolean strictEqual = shared.size() >= Math.min(set1.size(), set2.size());
				assertEquals(message, byCodon != 0 ? byCodon : strictEqual ? 0 : byAminoAcids, this.strictComparator.compare(m1, m2));
				assertEquals(message, byCodon != 0 ? byCodon : shared.size() > 0 ? 0 : byAminoAcids, this.lenientComparator.compare(m1, m2));
			}
		}
	}

	private static SortedSet<Character> characters(String text) {
		SortedSet<Character> set = new TreeSet<>();
		for (char c : text.toCharArray()) {
			set.add(c);
		}
		return set;
	}

}
